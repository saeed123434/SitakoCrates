package com.sitakocrates.gui;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import com.sitakocrates.util.CrateHeadUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class CrateGuiHolder implements InventoryHolder {

    public enum GuiType { PREVIEW, EDITOR, MAIN_MENU, ROLLING, MASS_SUMMARY }

    private final Crate crate;
    private final GuiType type;
    private Inventory inventory;
    private RollAnimationTask rollTask;

    public CrateGuiHolder(Crate crate, GuiType type) {
        this.crate = crate;
        this.type = type;
    }

    public CrateGuiHolder(GuiType type) {
        this(null, type);
    }

    @Override
    public Inventory getInventory() { return this.inventory; }
    public void setInventory(Inventory inventory) { this.inventory = inventory; }
    public Crate getCrate() { return this.crate; }
    public GuiType getType() { return this.type; }
    public RollAnimationTask getRollTask() { return this.rollTask; }
    public void setRollTask(RollAnimationTask rollTask) { this.rollTask = rollTask; }

    /**
     * Screenshot-3 Upgraded Reward Preview GUI:
     *   • Item Name (preserves enchantments!)
     *   <underlined>ᴀᴠᴀɪʟᴀʙʟᴇ ʀᴇᴡᴀʀᴅ</underlined>
     *
     *   • ᴄʜᴀɴᴄᴇ: X.X%
     *   (ᴄʀᴀᴛᴇ ʀᴇᴡᴀʀᴅ)
     *
     *   <underlined>ʀɪɢʜᴛ-ᴄʟɪᴄᴋ ᴛᴏ ᴏᴘᴇɴ</underlined>
     */
    public static void openPreview(Player player, Crate crate) {
        SitakoCratesPlugin plugin = SitakoCratesPlugin.getInstance();
        ArrayList<LootItem> items = new ArrayList<>(crate.getLootTable());
        items.sort(Comparator.comparingDouble(LootItem::getChance).reversed());
        int size = Math.min(54, Math.max(27, ((items.size() + 8) / 9) * 9));

        CrateGuiHolder holder = new CrateGuiHolder(crate, GuiType.PREVIEW);
        Component title = MiniMessage.miniMessage().deserialize("<dark_gray>" + CrateHeadUtil.toSmallCaps("preview") + " » </dark_gray>" + crate.getDisplayName());
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);

        double totalWeight = crate.getTotalWeight();
        String accent = crate.getAccentColor();

        for (int i = 0; i < items.size() && i < size; ++i) {
            LootItem loot = items.get(i);
            ItemStack item = loot.getItemStack();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                // Prefix display name with • bullet matching Screenshot 3
                String rawName;
                if (meta.hasDisplayName() && meta.displayName() != null) {
                    rawName = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
                } else {
                    rawName = formatMaterialName(item.getType());
                }
                if (!rawName.startsWith("•")) {
                    meta.displayName(CrateHeadUtil.parseNoItalic("<dark_gray>• </dark_gray><" + accent + ">" + rawName + "</" + accent + ">"));
                }

                List<Component> lore = meta.hasLore() && meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(CrateHeadUtil.parseNoItalic("<dark_gray><underlined>" + CrateHeadUtil.toSmallCaps("available reward") + "</underlined></dark_gray>"));
                lore.add(Component.empty());

                double pct = totalWeight > 0.0 ? (loot.getChance() / totalWeight) * 100.0 : loot.getChance();
                lore.add(CrateHeadUtil.parseNoItalic("<dark_gray>• </dark_gray><white>" + CrateHeadUtil.toSmallCaps("chance") + ": </white><" + accent + "><bold>"
                        + String.format(Locale.US, "%.1f", pct) + "%</bold></" + accent + ">"));
                lore.add(CrateHeadUtil.parseNoItalic("<gray>(" + CrateHeadUtil.toSmallCaps("crate reward") + ")</gray>"));

                if (loot.isRare()) {
                    lore.add(CrateHeadUtil.parseNoItalic("<gradient:#FFD700:#FF55FF><bold>★ " + CrateHeadUtil.toSmallCaps("rare broadcast reward") + " ★</bold></gradient>"));
                }
                if (crate.isNonDuplicate() && plugin.getDataManager() != null) {
                    boolean unlocked = plugin.getDataManager().hasUnlocked(player.getUniqueId(), crate.getName(), loot.getId());
                    if (unlocked) {
                        lore.add(CrateHeadUtil.parseNoItalic("<green><bold>✔ " + CrateHeadUtil.toSmallCaps("unlocked") + "</bold></green>"));
                    } else {
                        lore.add(CrateHeadUtil.parseNoItalic("<yellow><bold>⏳ " + CrateHeadUtil.toSmallCaps("not yet unlocked") + "</bold></yellow>"));
                    }
                }
                lore.add(Component.empty());
                lore.add(CrateHeadUtil.parseNoItalic("<" + accent + "><bold><underlined>" + CrateHeadUtil.toSmallCaps("right-click to open") + "</underlined></bold></" + accent + ">"));
                meta.lore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(i, item);
        }
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.2f);
    }

    public static void openEditor(Player player, Crate crate) {
        CrateGuiHolder holder = new CrateGuiHolder(crate, GuiType.EDITOR);
        Component title = MiniMessage.miniMessage().deserialize("<dark_aqua>Editor: </dark_aqua>" + crate.getDisplayName());
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);
        refreshEditor(inv, crate);
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
    }

    public static void refreshEditor(Inventory inv, Crate crate) {
        inv.clear();
        List<LootItem> items = crate.getLootTable();
        for (int i = 0; i < items.size() && i < 54; ++i) {
            LootItem loot = items.get(i);
            ItemStack item = loot.getItemStack();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                List<Component> lore = meta.hasLore() && meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(CrateHeadUtil.parseNoItalic("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
                lore.add(CrateHeadUtil.parseNoItalic("<gray>Drop Weight: <yellow>" + String.format(Locale.US, "%.2f", loot.getChance()) + "%</yellow>"));
                String rareStatus = loot.isRare() ? "<green>ENABLED</green>" : "<red>DISABLED</red>";
                lore.add(CrateHeadUtil.parseNoItalic("<gray>Rare Broadcast: " + rareStatus));
                if (!loot.getCommands().isEmpty()) {
                    lore.add(CrateHeadUtil.parseNoItalic("<gray>Commands: <aqua>" + loot.getCommands().size() + " configured</aqua>"));
                }
                lore.add(CrateHeadUtil.parseNoItalic("<yellow>▶ Left-Click to toggle Rare Broadcast</yellow>"));
                lore.add(CrateHeadUtil.parseNoItalic("<gold>▶ Right-Click to +1% Chance (Shift for -1%)</gold>"));
                lore.add(CrateHeadUtil.parseNoItalic("<red>▶ Drop Key (Q) or Middle-Click to Delete Item</red>"));
                meta.lore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(i, item);
        }
    }

    public static void openMainMenu(Player player) {
        SitakoCratesPlugin plugin = SitakoCratesPlugin.getInstance();
        ArrayList<Crate> crates = new ArrayList<>(plugin.getCrateManager().getAllCrates());
        int size = Math.min(54, Math.max(9, ((crates.size() + 8) / 9) * 9));
        CrateGuiHolder holder = new CrateGuiHolder(GuiType.MAIN_MENU);
        Component title = MiniMessage.miniMessage().deserialize("<gradient:#00FF5A:#FFD700><bold>✦ Sitako Crates</bold></gradient>");
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);

        NamespacedKey crateKey = new NamespacedKey(plugin, "crate_name");
        for (int i = 0; i < crates.size() && i < size; ++i) {
            Crate crate = crates.get(i);
            ItemStack icon = crate.getKeyItem().clone();
            if (icon.getType() == Material.AIR) {
                icon = new ItemStack(Material.CHEST);
            }
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.displayName(CrateHeadUtil.parseNoItalic(crate.getDisplayName()));
                ArrayList<Component> lore = new ArrayList<>();
                lore.add(CrateHeadUtil.parseNoItalic("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
                lore.add(CrateHeadUtil.parseNoItalic("<gray>Reward Level: " + CrateHeadUtil.formatRewardLevelDots(crate.getRewardLevel(), crate.getAccentColor())));
                lore.add(CrateHeadUtil.parseNoItalic("<gray>Animation: <aqua>" + crate.getAnimationType().name() + "</aqua>"));
                if (crate.isNonDuplicate()) {
                    int unlocked = plugin.getDataManager().getUnlockedCount(player.getUniqueId(), crate.getName());
                    lore.add(CrateHeadUtil.parseNoItalic("<gray>Collection: <gold>" + unlocked + "/" + crate.getLootTable().size() + "</gold>"));
                }
                int virtualKeys = plugin.getDataManager().getVirtualKeys(player.getUniqueId(), crate.getName());
                int physicalKeys = CrateHeadUtil.countPhysicalKeys(plugin, player, crate);
                lore.add(CrateHeadUtil.parseNoItalic("<gray>Keys: <aqua>" + virtualKeys + " Virtual</aqua> <dark_gray>|</dark_gray> <gold>" + physicalKeys + " Physical</gold>"));
                lore.add(CrateHeadUtil.parseNoItalic("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
                lore.add(CrateHeadUtil.parseNoItalic("<yellow>▶ Left-Click to Preview Rewards</yellow>"));
                lore.add(CrateHeadUtil.parseNoItalic("<green>▶ Right-Click to Roll (Uses 1 Key)</green>"));
                lore.add(CrateHeadUtil.parseNoItalic("<gold>▶ Shift-Right-Click to Mass Open (10x)</gold>"));
                meta.lore(lore);
                meta.getPersistentDataContainer().set(crateKey, PersistentDataType.STRING, crate.getName());
                icon.setItemMeta(meta);
            }
            inv.setItem(i, icon);
        }
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.1f);
    }

    private static String formatMaterialName(Material mat) {
        String[] parts = mat.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
            }
        }
        return sb.toString();
    }
}
