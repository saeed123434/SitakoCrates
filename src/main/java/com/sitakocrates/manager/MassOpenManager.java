package com.sitakocrates.manager;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.gui.CrateGuiHolder;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class MassOpenManager {
    private final SitakoCratesPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public MassOpenManager(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean executeMassOpen(Player player, Crate crate, int amount) {
        if (amount <= 0 || amount > 50) {
            player.sendMessage(this.miniMessage.deserialize("<red>You can only mass open between 1 and 50 crates at a time.</red>"));
            return false;
        }
        if (crate.getLootTable().isEmpty()) {
            player.sendMessage(this.miniMessage.deserialize("<red>This crate has no rewards configured!</red>"));
            return false;
        }
        if (crate.isNonDuplicate() && crate.isCompleted(player.getUniqueId(), this.plugin.getDataManager())) {
            player.sendMessage(this.miniMessage.deserialize("<gradient:#FFD700:#00FFAA><bold>\u2605 CRATE COMPLETED! \u2605</bold></gradient> <green>You have already unlocked all rewards in this crate!</green>"));
            return false;
        }
        ItemStack keyItem = crate.getKeyItem();
        int physicalKeys = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || !item.isSimilar(keyItem)) continue;
            physicalKeys += item.getAmount();
        }
        int virtualKeys = this.plugin.getDataManager().getVirtualKeys(player.getUniqueId(), crate.getName());
        int totalAvailable = physicalKeys + virtualKeys;
        if (totalAvailable < amount) {
            player.sendMessage(this.miniMessage.deserialize("<red>You only have <yellow><total></yellow> keys (<gold><phys> physical</gold>, <aqua><virt> virtual</aqua>), but need <yellow><needed></yellow>!</red>", new TagResolver[]{Placeholder.parsed((String)"total", (String)String.valueOf(totalAvailable)), Placeholder.parsed((String)"phys", (String)String.valueOf(physicalKeys)), Placeholder.parsed((String)"virt", (String)String.valueOf(virtualKeys)), Placeholder.parsed((String)"needed", (String)String.valueOf(amount))}));
            return false;
        }
        int toDeduct = amount;
        int physicalDeducted = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (toDeduct <= 0) break;
            if (item == null || !item.isSimilar(keyItem)) continue;
            int take = Math.min(item.getAmount(), toDeduct);
            item.setAmount(item.getAmount() - take);
            toDeduct -= take;
            physicalDeducted += take;
        }
        int virtualDeducted = 0;
        if (toDeduct > 0) {
            virtualDeducted = toDeduct;
            this.plugin.getDataManager().removeVirtualKeys(player.getUniqueId(), crate.getName(), virtualDeducted);
        }
        ArrayList<LootItem> wonItems = new ArrayList<LootItem>();
        boolean rareFound = false;
        for (int i = 0; i < amount; ++i) {
            LootItem prize = crate.selectRandomItem(player.getUniqueId(), this.plugin.getDataManager());
            if (prize == null) {
                int unused = amount - i;
                this.plugin.getDataManager().addVirtualKeys(player.getUniqueId(), crate.getName(), unused);
                player.sendMessage(this.miniMessage.deserialize(("<yellow>Crate completed mid-spin! Refunded <white>" + unused + "</white> keys.</yellow>")));
                break;
            }
            wonItems.add(prize);
            if (prize.isRare()) {
                rareFound = true;
            }
            if (crate.isNonDuplicate()) {
                this.plugin.getDataManager().markUnlocked(player.getUniqueId(), crate.getName(), prize.getId());
            }
            prize.executeCommands(player);
        }
        for (LootItem prize : wonItems) {
            ItemStack stack = prize.getItemStack();
            if (stack.getType() == Material.AIR) continue;
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{stack});
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
        if (rareFound) {
            this.plugin.getVisualManager().playRareWinEffects(player, crate, (LootItem)wonItems.get(wonItems.size() - 1));
        } else {
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
        }
        player.sendMessage(this.miniMessage.deserialize("<green>Mass opened <white><count></white>x <crate_name><green>! (Deducted <gold><phys> physical</gold>, <aqua><virt> virtual</aqua> keys)</green>", new TagResolver[]{Placeholder.parsed((String)"count", (String)String.valueOf(wonItems.size())), Placeholder.component((String)"crate_name", (ComponentLike)this.miniMessage.deserialize(crate.getDisplayName())), Placeholder.parsed((String)"phys", (String)String.valueOf(physicalDeducted)), Placeholder.parsed((String)"virt", (String)String.valueOf(virtualDeducted))}));
        this.displaySummaryGui(player, crate, wonItems);
        return true;
    }

    private void displaySummaryGui(Player player, Crate crate, List<LootItem> wonItems) {
        int size = Math.min(54, Math.max(9, (wonItems.size() + 8) / 9 * 9));
        CrateGuiHolder holder = new CrateGuiHolder(crate, CrateGuiHolder.GuiType.MASS_SUMMARY);
        Component title = this.miniMessage.deserialize(("<green>Mass Open Results (x" + wonItems.size() + ")</green>"));
        Inventory inv = Bukkit.createInventory((InventoryHolder)holder, (int)size, (Component)title);
        holder.setInventory(inv);
        for (int i = 0; i < wonItems.size() && i < size; ++i) {
            inv.setItem(i, wonItems.get(i).getItemStack());
        }
        player.openInventory(inv);
    }
}

