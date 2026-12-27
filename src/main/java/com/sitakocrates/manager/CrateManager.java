package com.sitakocrates.manager;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public class CrateManager {
    private final SitakoCratesPlugin plugin;
    private final File cratesFile;
    private final Map<String, Crate> cratesByName = new ConcurrentHashMap<String, Crate>();
    private final Map<String, Crate> cratesByLocationKey = new ConcurrentHashMap<String, Crate>();

    public CrateManager(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
        this.cratesFile = new File(plugin.getDataFolder(), "crates.yml");
    }

    public static String toLocationKey(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return "";
        }
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    public synchronized void loadCrates() {
        YamlConfiguration config;
        ConfigurationSection cratesSection;
        this.cratesByName.clear();
        this.cratesByLocationKey.clear();
        if (!this.cratesFile.exists()) {
            this.plugin.getDataFolder().mkdirs();
            try {
                this.cratesFile.createNewFile();
            }
            catch (IOException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Could not create crates.yml", e);
                return;
            }
        }
        if ((cratesSection = (config = YamlConfiguration.loadConfiguration((File)this.cratesFile)).getConfigurationSection("crates")) == null) {
            this.plugin.getLogger().info("No existing crates found in crates.yml.");
            return;
        }
        for (String key : cratesSection.getKeys(false)) {
            ConfigurationSection section = cratesSection.getConfigurationSection(key);
            if (section == null) continue;
            try {
                Map values = section.getValues(true);
                Crate crate = Crate.deserialize(values);
                this.registerInMemory(crate);
            }
            catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Failed to load crate '" + key + "' from crates.yml", e);
            }
        }
        this.plugin.getLogger().info("Successfully loaded " + this.cratesByName.size() + " crates from crates.yml.");
    }

    private void registerInMemory(Crate crate) {
        this.cratesByName.put(crate.getName().toLowerCase(), crate);
        this.cratesByLocationKey.put(CrateManager.toLocationKey(crate.getLocation()), crate);
    }

    private void unregisterInMemory(Crate crate) {
        this.cratesByName.remove(crate.getName().toLowerCase());
        this.cratesByLocationKey.remove(CrateManager.toLocationKey(crate.getLocation()));
    }

    public synchronized void saveCrates(boolean async) {
        Runnable saveTask = () -> {
            YamlConfiguration config = new YamlConfiguration();
            ConfigurationSection cratesSection = config.createSection("crates");
            for (Crate crate : this.cratesByName.values()) {
                ConfigurationSection section = cratesSection.createSection(crate.getName());
                Map<String, Object> serialized = crate.serialize();
                for (Map.Entry<String, Object> entry : serialized.entrySet()) {
                    section.set(entry.getKey(), entry.getValue());
                }
            }
            try {
                config.save(this.cratesFile);
            }
            catch (IOException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Could not save crates to crates.yml", e);
            }
        };
        if (async && this.plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously((Plugin)this.plugin, saveTask);
        } else {
            saveTask.run();
        }
    }

    public Crate getCrate(String name) {
        if (name == null) {
            return null;
        }
        return this.cratesByName.get(name.toLowerCase());
    }

    public Crate getCrateAt(Location loc) {
        if (loc == null) {
            return null;
        }
        return this.cratesByLocationKey.get(CrateManager.toLocationKey(loc));
    }

    public Collection<Crate> getAllCrates() {
        return Collections.unmodifiableCollection(this.cratesByName.values());
    }

    public synchronized Crate createCrate(String name, String displayName, Location loc, ItemStack keyItem) {
        if (this.getCrate(name) != null) {
            throw new IllegalArgumentException("A crate with name '" + name + "' already exists!");
        }
        if (this.getCrateAt(loc) != null) {
            throw new IllegalArgumentException("This chest block is already registered as a crate!");
        }
        Crate crate = new Crate(name, displayName, loc, keyItem);
        this.registerInMemory(crate);
        this.saveCrates(true);
        if (this.plugin.getVisualManager() != null) {
            this.plugin.getVisualManager().spawnHologram(crate);
        }
        return crate;
    }

    public synchronized boolean removeCrate(String name) {
        Crate crate = this.getCrate(name);
        if (crate == null) {
            return false;
        }
        if (this.plugin.getVisualManager() != null) {
            this.plugin.getVisualManager().removeHologram(crate);
        }
        this.unregisterInMemory(crate);
        this.saveCrates(true);
        return true;
    }

    public synchronized void addItemToCrate(Crate crate, ItemStack item, double chance, boolean rare) {
        LootItem lootItem = new LootItem(item, chance, rare);
        crate.addLootItem(lootItem);
        this.saveCrates(true);
    }
}

