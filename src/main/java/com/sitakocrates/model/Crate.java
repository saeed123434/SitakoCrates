package com.sitakocrates.model;

import com.sitakocrates.manager.DataManager;
import com.sitakocrates.util.CrateHeadUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

public class Crate {
    private final String name;
    private String displayName;
    private Location location;
    private ItemStack keyItem;
    private final List<LootItem> lootTable;
    private UUID hologramUuid;
    private UUID centerpieceUuid;
    private AnimationType animationType = AnimationType.CSGO;
    private boolean nonDuplicate = false;

    // Visual Overhaul Properties (Screenshot 2 & 3 styling)
    private String subtitle = "CRATE REWARDS";
    private String description = "OPEN THIS CRATE TO GET\\nEXCLUSIVE ITEMS, YOU NEED KEYS\\nTO OPEN THIS CRATE";
    private int rewardLevel = 3;
    private String accentColor = "#55FF55";
    private String centerpieceTexture = CrateHeadUtil.DEFAULT_LUCKY_CUBE_HASH;
    private String keyTexture = CrateHeadUtil.DEFAULT_KEY_HEAD_HASH;

    public Crate(String name, String displayName, Location location, ItemStack keyItem, List<LootItem> lootTable,
                 UUID hologramUuid, AnimationType animationType, boolean nonDuplicate) {
        this.name = Objects.requireNonNull(name, "name cannot be null");
        this.displayName = displayName != null && !displayName.isBlank()
                ? displayName
                : "<gradient:#55FF55:#00D26A><bold>⚡ " + name.toUpperCase(Locale.ROOT) + " CRATE ⚡</bold></gradient>";
        this.location = Objects.requireNonNull(location, "location cannot be null");
        this.keyItem = Objects.requireNonNull(keyItem, "keyItem cannot be null").clone();
        this.keyItem.setAmount(1);
        this.lootTable = lootTable != null ? new CopyOnWriteArrayList<>(lootTable) : new CopyOnWriteArrayList<>();
        this.hologramUuid = hologramUuid;
        this.animationType = animationType != null ? animationType : AnimationType.CSGO;
        this.nonDuplicate = nonDuplicate;
    }

    public Crate(String name, String displayName, Location location, ItemStack keyItem, List<LootItem> lootTable, UUID hologramUuid) {
        this(name, displayName, location, keyItem, lootTable, hologramUuid, AnimationType.CSGO, false);
    }

    public Crate(String name, String displayName, Location location, ItemStack keyItem) {
        this(name, displayName, location, keyItem, new ArrayList<>(), null, AnimationType.CSGO, false);
    }

    public String getName() { return this.name; }
    public String getDisplayName() { return this.displayName; }
    public void setDisplayName(String displayName) {
        this.displayName = displayName != null && !displayName.isBlank() ? displayName : "<gold>" + this.name + "</gold>";
    }

    public Location getLocation() { return this.location.clone(); }
    public void setLocation(Location location) { this.location = Objects.requireNonNull(location, "location cannot be null").clone(); }

    public ItemStack getKeyItem() { return this.keyItem.clone(); }
    public void setKeyItem(ItemStack keyItem) {
        this.keyItem = Objects.requireNonNull(keyItem, "keyItem cannot be null").clone();
        this.keyItem.setAmount(1);
    }

    public List<LootItem> getLootTable() { return this.lootTable; }

    public UUID getHologramUuid() { return this.hologramUuid; }
    public void setHologramUuid(UUID hologramUuid) { this.hologramUuid = hologramUuid; }

    public UUID getCenterpieceUuid() { return this.centerpieceUuid; }
    public void setCenterpieceUuid(UUID centerpieceUuid) { this.centerpieceUuid = centerpieceUuid; }

    public AnimationType getAnimationType() { return this.animationType; }
    public void setAnimationType(AnimationType animationType) { this.animationType = animationType != null ? animationType : AnimationType.CSGO; }

    public boolean isNonDuplicate() { return this.nonDuplicate; }
    public void setNonDuplicate(boolean nonDuplicate) { this.nonDuplicate = nonDuplicate; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle != null ? subtitle : "CRATE REWARDS"; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description != null ? description : ""; }

    public int getRewardLevel() { return rewardLevel; }
    public void setRewardLevel(int rewardLevel) { this.rewardLevel = Math.max(1, Math.min(3, rewardLevel)); }

    public String getAccentColor() { return accentColor; }
    public void setAccentColor(String accentColor) {
        if (accentColor != null && accentColor.matches("^#[0-9a-fA-F]{6}$")) {
            this.accentColor = accentColor;
        }
    }

    public String getCenterpieceTexture() { return centerpieceTexture; }
    public void setCenterpieceTexture(String centerpieceTexture) {
        if (centerpieceTexture != null && !centerpieceTexture.isBlank()) {
            this.centerpieceTexture = centerpieceTexture;
        }
    }

    public String getKeyTexture() { return keyTexture; }
    public void setKeyTexture(String keyTexture) {
        if (keyTexture != null && !keyTexture.isBlank()) {
            this.keyTexture = keyTexture;
        }
    }

    public void addLootItem(LootItem item) {
        if (item != null) this.lootTable.add(item);
    }

    public boolean removeLootItem(String id) {
        return this.lootTable.removeIf(item -> item.getId().equals(id));
    }

    public double getTotalWeight() {
        double total = 0.0;
        for (LootItem item : this.lootTable) {
            total += item.getChance();
        }
        return total;
    }

    public boolean isCompleted(UUID playerUuid, DataManager dataManager) {
        if (!this.nonDuplicate || playerUuid == null || dataManager == null || this.lootTable.isEmpty()) {
            return false;
        }
        return dataManager.getUnlockedCount(playerUuid, this.name) >= this.lootTable.size();
    }

    public List<LootItem> getAvailablePrizes(UUID playerUuid, DataManager dataManager) {
        if (!this.nonDuplicate || playerUuid == null || dataManager == null) {
            return new ArrayList<>(this.lootTable);
        }
        ArrayList<LootItem> available = new ArrayList<>();
        for (LootItem item : this.lootTable) {
            if (dataManager.hasUnlocked(playerUuid, this.name, item.getId())) continue;
            available.add(item);
        }
        return available;
    }

    public LootItem selectRandomItem(UUID playerUuid, DataManager dataManager) {
        List<LootItem> pool = this.getAvailablePrizes(playerUuid, dataManager);
        if (pool.isEmpty()) return null;
        double totalWeight = 0.0;
        for (LootItem item : pool) totalWeight += item.getChance();
        if (totalWeight <= 0.0) {
            return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }
        double randomValue = ThreadLocalRandom.current().nextDouble(0.0, totalWeight);
        double cumulative = 0.0;
        for (LootItem item : pool) {
            if (randomValue <= (cumulative += item.getChance())) {
                return item;
            }
        }
        return pool.get(pool.size() - 1);
    }

    public LootItem selectRandomItem() {
        return this.selectRandomItem(null, null);
    }

    public Map<String, Object> serialize() {
        HashMap<String, Object> map = new HashMap<>();
        map.put("name", this.name);
        map.put("displayName", this.displayName);
        HashMap<String, Object> locMap = new HashMap<>();
        locMap.put("world", this.location.getWorld() != null ? this.location.getWorld().getName() : "world");
        locMap.put("x", this.location.getBlockX());
        locMap.put("y", this.location.getBlockY());
        locMap.put("z", this.location.getBlockZ());
        map.put("location", locMap);
        map.put("keyItem", this.keyItem.clone());
        ArrayList<Map<String, Object>> serializedLoot = new ArrayList<>();
        for (LootItem lootItem : this.lootTable) {
            serializedLoot.add(lootItem.serialize());
        }
        map.put("lootTable", serializedLoot);
        if (this.hologramUuid != null) {
            map.put("hologramUuid", this.hologramUuid.toString());
        }
        map.put("animationType", this.animationType.name());
        map.put("nonDuplicate", this.nonDuplicate);
        map.put("subtitle", this.subtitle);
        map.put("description", this.description);
        map.put("rewardLevel", this.rewardLevel);
        map.put("accentColor", this.accentColor);
        map.put("centerpieceTexture", this.centerpieceTexture);
        map.put("keyTexture", this.keyTexture);
        return map;
    }

    @SuppressWarnings("unchecked")
    public static Crate deserialize(Map<String, Object> map) {
        String name = (String) map.get("name");
        String displayName = (String) map.getOrDefault("displayName", name);
        Map<String, Object> locMap = (Map<String, Object>) map.get("location");
        if (locMap == null) {
            throw new IllegalArgumentException("Crate missing location data: " + name);
        }
        String worldName = String.valueOf(locMap.getOrDefault("world", "world"));
        World world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        int x = ((Number) locMap.getOrDefault("x", 0)).intValue();
        int y = ((Number) locMap.getOrDefault("y", 64)).intValue();
        int z = ((Number) locMap.getOrDefault("z", 0)).intValue();
        Location loc = new Location(world, x, y, z);
        ItemStack keyItem = (ItemStack) map.get("keyItem");
        if (keyItem == null) {
            throw new IllegalArgumentException("Crate missing keyItem data: " + name);
        }
        ArrayList<LootItem> loot = new ArrayList<>();
        Object rawLoot = map.get("lootTable");
        if (rawLoot instanceof List<?> list) {
            for (Object obj : list) {
                if (obj instanceof Map<?, ?> itemMap) {
                    loot.add(LootItem.deserialize((Map<String, Object>) itemMap));
                }
            }
        }
        UUID holoUuid = null;
        if (map.containsKey("hologramUuid")) {
            try { holoUuid = UUID.fromString(String.valueOf(map.get("hologramUuid"))); } catch (Exception ignored) {}
        }
        AnimationType anim = AnimationType.fromString(String.valueOf(map.getOrDefault("animationType", "CSGO")));
        boolean nonDup = Boolean.TRUE.equals(map.get("nonDuplicate"));

        Crate crate = new Crate(name, displayName, loc, keyItem, loot, holoUuid, anim, nonDup);
        if (map.containsKey("subtitle")) crate.setSubtitle(String.valueOf(map.get("subtitle")));
        if (map.containsKey("description")) crate.setDescription(String.valueOf(map.get("description")));
        if (map.get("rewardLevel") instanceof Number num) crate.setRewardLevel(num.intValue());
        if (map.containsKey("accentColor")) crate.setAccentColor(String.valueOf(map.get("accentColor")));
        if (map.containsKey("centerpieceTexture")) crate.setCenterpieceTexture(String.valueOf(map.get("centerpieceTexture")));
        if (map.containsKey("keyTexture")) crate.setKeyTexture(String.valueOf(map.get("keyTexture")));
        return crate;
    }
}
