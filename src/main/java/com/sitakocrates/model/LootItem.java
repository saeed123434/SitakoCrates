package com.sitakocrates.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class LootItem {
    private final String id;
    private ItemStack itemStack;
    private double chance;
    private boolean rare;
    private final List<String> commands;

    public LootItem(String id, ItemStack itemStack, double chance, boolean rare, List<String> commands) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.itemStack = Objects.requireNonNull(itemStack, "itemStack cannot be null").clone();
        this.chance = Math.max(0.001, chance);
        this.rare = rare;
        this.commands = commands != null ? new ArrayList<String>(commands) : new ArrayList();
    }

    public LootItem(String id, ItemStack itemStack, double chance, boolean rare) {
        this(id, itemStack, chance, rare, new ArrayList<String>());
    }

    public LootItem(ItemStack itemStack, double chance, boolean rare) {
        this(UUID.randomUUID().toString(), itemStack, chance, rare, new ArrayList<String>());
    }

    public String getId() {
        return this.id;
    }

    public ItemStack getItemStack() {
        return this.itemStack.clone();
    }

    public void setItemStack(ItemStack itemStack) {
        this.itemStack = Objects.requireNonNull(itemStack, "itemStack cannot be null").clone();
    }

    public double getChance() {
        return this.chance;
    }

    public void setChance(double chance) {
        this.chance = Math.max(0.001, chance);
    }

    public boolean isRare() {
        return this.rare;
    }

    public void setRare(boolean rare) {
        this.rare = rare;
    }

    public List<String> getCommands() {
        return this.commands;
    }

    public void addCommand(String command) {
        if (command != null && !command.isBlank()) {
            this.commands.add(command.trim());
        }
    }

    public void executeCommands(Player player) {
        if (player == null || this.commands.isEmpty()) {
            return;
        }
        for (String cmd : this.commands) {
            String processed = cmd.replace("%player%", player.getName()).replace("%uuid%", player.getUniqueId().toString());
            if (processed.startsWith("/")) {
                processed = processed.substring(1);
            }
            String toRun = processed;
            Bukkit.getScheduler().runTask(Bukkit.getPluginManager().getPlugin("SitakoCrates"), () -> Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)toRun));
        }
    }

    public Map<String, Object> serialize() {
        HashMap<String, Object> map = new HashMap<String, Object>();
        map.put("id", this.id);
        map.put("item", this.itemStack.clone());
        map.put("chance", this.chance);
        map.put("rare", this.rare);
        if (!this.commands.isEmpty()) {
            map.put("commands", new ArrayList<String>(this.commands));
        }
        return map;
    }

    public static LootItem deserialize(Map<String, Object> map) {
        String id = (String)map.getOrDefault("id", UUID.randomUUID().toString());
        ItemStack item = (ItemStack)map.get("item");
        if (item == null) {
            throw new IllegalArgumentException("Serialized LootItem is missing item data");
        }
        double chance = 1.0;
        Object rawChance = map.get("chance");
        if (rawChance instanceof Number) {
            Number number = (Number)rawChance;
            chance = number.doubleValue();
        }
        boolean rare = Boolean.TRUE.equals(map.get("rare"));
        ArrayList<String> cmds = new ArrayList<String>();
        Object rawCmds = map.get("commands");
        if (rawCmds instanceof List) {
            List list = (List)rawCmds;
            for (Object obj : list) {
                if (obj == null) continue;
                cmds.add(obj.toString());
            }
        }
        return new LootItem(id, item, chance, rare, cmds);
    }

    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || this.getClass() != o.getClass()) {
            return false;
        }
        LootItem lootItem = (LootItem)o;
        return Objects.equals(this.id, lootItem.id);
    }

    public int hashCode() {
        return Objects.hash(this.id);
    }
}

