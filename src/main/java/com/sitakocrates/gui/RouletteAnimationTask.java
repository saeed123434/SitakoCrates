package com.sitakocrates.gui;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.gui.CrateGuiHolder;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

public class RouletteAnimationTask
extends BukkitRunnable {
    private static final int INVENTORY_SIZE = 27;
    private static final int CENTER_SLOT = 13;
    private static final int[] PERIMETER = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 17, 26, 25, 24, 23, 22, 21, 20, 19, 18, 9};
    private static final int TOTAL_STEPS = 40;
    private final SitakoCratesPlugin plugin;
    private final Player player;
    private final Crate crate;
    private final LootItem winningItem;
    private final Inventory inventory;
    private final AtomicBoolean finalized = new AtomicBoolean(false);
    private int step = 0;
    private int ticksUntilNext = 1;
    private boolean completed = false;
    private int celebrationTicks = 0;

    public RouletteAnimationTask(SitakoCratesPlugin plugin, Player player, Crate crate, LootItem winningItem) {
        this.plugin = plugin;
        this.player = player;
        this.crate = crate;
        this.winningItem = winningItem;
        CrateGuiHolder holder = new CrateGuiHolder(crate, CrateGuiHolder.GuiType.ROLLING);
        Component title = MiniMessage.miniMessage().deserialize(("<gradient:#FF55FF:#FFAA00><bold>Roulette: </bold></gradient>" + crate.getDisplayName()));
        this.inventory = Bukkit.createInventory((InventoryHolder)holder, (int)27, (Component)title);
        holder.setInventory(this.inventory);
        this.initializeGui();
    }

    private void initializeGui() {
        ItemStack filler = this.createPane(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; ++i) {
            this.inventory.setItem(i, filler);
        }
        for (int slot : PERIMETER) {
            LootItem rand = this.crate.selectRandomItem(this.player.getUniqueId(), this.plugin.getDataManager());
            if (rand == null) continue;
            this.inventory.setItem(slot, rand.getItemStack());
        }
        ItemStack mystery = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = mystery.getItemMeta();
        if (meta != null) {
            meta.displayName(MiniMessage.miniMessage().deserialize("<gradient:#FFD700:#FFA500><bold>? SPINNING ?</bold></gradient>"));
            mystery.setItemMeta(meta);
        }
        this.inventory.setItem(13, mystery);
    }

    private ItemStack createPane(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MiniMessage.miniMessage().deserialize(name));
            item.setItemMeta(meta);
        }
        return item;
    }

    public void start() {
        this.player.openInventory(this.inventory);
        this.runTaskTimer((Plugin)this.plugin, 1L, 1L);
    }

    public void run() {
        if (!this.player.isOnline()) {
            this.finalizeAndAward();
            this.cancel();
            return;
        }
        if (this.completed) {
            ++this.celebrationTicks;
            if (this.celebrationTicks >= 30) {
                this.cancel();
            }
            return;
        }
        --this.ticksUntilNext;
        if (this.ticksUntilNext > 0) {
            return;
        }
        ++this.step;
        int currentSlot = PERIMETER[this.step % PERIMETER.length];
        this.player.playSound(this.player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
        this.inventory.setItem(13, this.winningItem.getItemStack());
        if (this.step >= 40) {
            this.completed = true;
            this.inventory.setItem(currentSlot, this.winningItem.getItemStack());
            this.inventory.setItem(13, this.winningItem.getItemStack());
            this.finalizeAndAward();
            return;
        }
        this.ticksUntilNext = this.step <= 20 ? 1 : (this.step <= 28 ? 2 : (this.step <= 34 ? 3 : (this.step <= 38 ? 5 : 8)));
    }

    public synchronized void finalizeAndAward() {
        if (!this.finalized.compareAndSet(false, true)) {
            return;
        }
        try {
            this.cancel();
        }
        catch (IllegalStateException illegalStateException) {
            // empty catch block
        }
        if (this.crate.isNonDuplicate() && this.plugin.getDataManager() != null) {
            this.plugin.getDataManager().markUnlocked(this.player.getUniqueId(), this.crate.getName(), this.winningItem.getId());
        }
        this.winningItem.executeCommands(this.player);
        ItemStack reward = this.winningItem.getItemStack();
        if (reward != null && reward.getType() != Material.AIR) {
            if (this.player.isOnline()) {
                HashMap<Integer, ItemStack> leftovers = this.player.getInventory().addItem(new ItemStack[]{reward});
                for (ItemStack drop : leftovers.values()) {
                    this.player.getWorld().dropItemNaturally(this.player.getLocation(), drop);
                }
                if (this.winningItem.isRare()) {
                    this.plugin.getVisualManager().playRareWinEffects(this.player, this.crate, this.winningItem);
                } else {
                    this.plugin.getVisualManager().playStandardWinEffects(this.player, this.crate, this.winningItem);
                }
            } else if (this.plugin.getDataManager() != null) {
                this.plugin.getDataManager().addPendingReward(this.player.getUniqueId(), reward);
            }
        }
    }
}

