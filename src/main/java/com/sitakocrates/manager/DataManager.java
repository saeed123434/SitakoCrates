package com.sitakocrates.manager;

import com.sitakocrates.SitakoCratesPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public class DataManager {
    private final SitakoCratesPlugin plugin;
    private final File dataFile;
    private final Map<UUID, Map<String, Integer>> virtualKeys = new ConcurrentHashMap<UUID, Map<String, Integer>>();
    private final Map<UUID, Map<String, Set<String>>> unlockedPrizes = new ConcurrentHashMap<UUID, Map<String, Set<String>>>();
    private final Map<UUID, List<ItemStack>> pendingRewards = new ConcurrentHashMap<UUID, List<ItemStack>>();

    public DataManager(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
    }

    public synchronized void loadData() {
        YamlConfiguration config;
        this.virtualKeys.clear();
        this.unlockedPrizes.clear();
        this.pendingRewards.clear();
        if (!this.dataFile.exists()) {
            this.plugin.getDataFolder().mkdirs();
            try {
                this.dataFile.createNewFile();
            }
            catch (IOException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Could not create data.yml", e);
                return;
            }
        }
        if ((config = YamlConfiguration.loadConfiguration((File)this.dataFile)).contains("players")) {
            for (String uuidStr : config.getConfigurationSection("players").getKeys(false)) {
                try {
                    List rawList;
                    String rewardPath;
                    String unlockPath;
                    UUID uuid = UUID.fromString(uuidStr);
                    String keyPath = "players." + uuidStr + ".keys";
                    if (config.contains(keyPath)) {
                        ConcurrentHashMap<String, Integer> keyMap = new ConcurrentHashMap<String, Integer>();
                        for (Object crate : config.getConfigurationSection(keyPath).getKeys(false)) {
                            keyMap.put(((String)crate).toLowerCase(), config.getInt(keyPath + "." + (String)crate, 0));
                        }
                        this.virtualKeys.put(uuid, keyMap);
                    }
                    if (config.contains(unlockPath = "players." + uuidStr + ".unlocked")) {
                        ConcurrentHashMap<String, Set<String>> unlockMap = new ConcurrentHashMap<>();
                        for (String crate2 : config.getConfigurationSection(unlockPath).getKeys(false)) {
                            List<String> list = config.getStringList(unlockPath + "." + crate2);
                            unlockMap.put(crate2.toLowerCase(), new HashSet<>(list));
                        }
                        this.unlockedPrizes.put(uuid, unlockMap);
                    }
                    if (!config.contains(rewardPath = "players." + uuidStr + ".pending_rewards") || (rawList = config.getList(rewardPath)) == null) continue;
                    CopyOnWriteArrayList<ItemStack> list = new CopyOnWriteArrayList<ItemStack>();
                    for (Object obj : rawList) {
                        if (!(obj instanceof ItemStack)) continue;
                        ItemStack stack = (ItemStack)obj;
                        list.add(stack);
                    }
                    if (list.isEmpty()) continue;
                    this.pendingRewards.put(uuid, list);
                }
                catch (IllegalArgumentException illegalArgumentException) {}
            }
        }
        this.plugin.getLogger().info("Successfully loaded player data from data.yml.");
    }

    public synchronized void saveData(boolean async) {
        Runnable task = () -> {
            String uuidStr;
            YamlConfiguration config = new YamlConfiguration();
            for (Map.Entry<UUID, Map<String, Integer>> entry : this.virtualKeys.entrySet()) {
                uuidStr = entry.getKey().toString();
                for (Map.Entry<String, Integer> keyEntry : entry.getValue().entrySet()) {
                    if (keyEntry.getValue() <= 0) continue;
                    config.set("players." + uuidStr + ".keys." + keyEntry.getKey(), (Object)keyEntry.getValue());
                }
            }
            for (Map.Entry<UUID, Map<String, Set<String>>> entry : this.unlockedPrizes.entrySet()) {
                uuidStr = entry.getKey().toString();
                for (Map.Entry<String, Set<String>> crateEntry : entry.getValue().entrySet()) {
                    if (crateEntry.getValue().isEmpty()) continue;
                    config.set("players." + uuidStr + ".unlocked." + crateEntry.getKey(), new ArrayList<>(crateEntry.getValue()));
                }
            }
            for (Map.Entry<UUID, List<ItemStack>> entry : this.pendingRewards.entrySet()) {
                uuidStr = entry.getKey().toString();
                if (entry.getValue().isEmpty()) continue;
                config.set("players." + uuidStr + ".pending_rewards", new ArrayList<>(entry.getValue()));
            }
            try {
                config.save(this.dataFile);
            }
            catch (IOException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Could not save player data to data.yml", e);
            }
        };
        if (async && this.plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously((Plugin)this.plugin, task);
        } else {
            task.run();
        }
    }

    public int getVirtualKeys(UUID uuid, String crateName) {
        if (uuid == null || crateName == null) {
            return 0;
        }
        Map<String, Integer> map = this.virtualKeys.get(uuid);
        if (map == null) {
            return 0;
        }
        return map.getOrDefault(crateName.toLowerCase(), 0);
    }

    public void addVirtualKeys(UUID uuid, String crateName, int amount) {
        if (uuid == null || crateName == null || amount <= 0) {
            return;
        }
        this.virtualKeys.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).merge(crateName.toLowerCase(), amount, Integer::sum);
        this.saveData(true);
    }

    public boolean removeVirtualKeys(UUID uuid, String crateName, int amount) {
        if (uuid == null || crateName == null || amount <= 0) {
            return false;
        }
        Map<String, Integer> map = this.virtualKeys.get(uuid);
        if (map == null) {
            return false;
        }
        int current = map.getOrDefault(crateName.toLowerCase(), 0);
        if (current < amount) {
            return false;
        }
        map.put(crateName.toLowerCase(), current - amount);
        this.saveData(true);
        return true;
    }

    public Map<String, Integer> getAllVirtualKeys(UUID uuid) {
        if (uuid == null) {
            return Collections.emptyMap();
        }
        return this.virtualKeys.getOrDefault(uuid, Collections.emptyMap());
    }

    public boolean hasUnlocked(UUID uuid, String crateName, String prizeId) {
        if (uuid == null || crateName == null || prizeId == null) {
            return false;
        }
        Map<String, Set<String>> map = this.unlockedPrizes.get(uuid);
        if (map == null) {
            return false;
        }
        Set<String> set = map.get(crateName.toLowerCase());
        return set != null && set.contains(prizeId);
    }

    public void markUnlocked(UUID uuid, String crateName, String prizeId) {
        if (uuid == null || crateName == null || prizeId == null) {
            return;
        }
        this.unlockedPrizes.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).computeIfAbsent(crateName.toLowerCase(), k -> ConcurrentHashMap.newKeySet()).add(prizeId);
        this.saveData(true);
    }

    public Set<String> getUnlockedPrizeIds(UUID uuid, String crateName) {
        if (uuid == null || crateName == null) {
            return Collections.emptySet();
        }
        Map<String, Set<String>> map = this.unlockedPrizes.get(uuid);
        if (map == null) {
            return Collections.emptySet();
        }
        return map.getOrDefault(crateName.toLowerCase(), Collections.emptySet());
    }

    public int getUnlockedCount(UUID uuid, String crateName) {
        return this.getUnlockedPrizeIds(uuid, crateName).size();
    }

    public void resetUnlocks(UUID uuid, String crateName) {
        if (uuid == null || crateName == null) {
            return;
        }
        Map<String, Set<String>> map = this.unlockedPrizes.get(uuid);
        if (map != null) {
            map.remove(crateName.toLowerCase());
            this.saveData(true);
        }
    }

    public void addPendingReward(UUID uuid, ItemStack item) {
        if (uuid == null || item == null || item.getType() == Material.AIR) {
            return;
        }
        this.pendingRewards.computeIfAbsent(uuid, k -> new CopyOnWriteArrayList()).add(item.clone());
        this.saveData(true);
    }

    public List<ItemStack> claimPendingRewards(UUID uuid) {
        if (uuid == null) {
            return Collections.emptyList();
        }
        List<ItemStack> list = this.pendingRewards.remove(uuid);
        if (list != null && !list.isEmpty()) {
            this.saveData(true);
            return list;
        }
        return Collections.emptyList();
    }
}

