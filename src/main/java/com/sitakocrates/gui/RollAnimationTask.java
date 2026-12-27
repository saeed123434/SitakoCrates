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

public class RollAnimationTask
extends BukkitRunnable {
    private static final int INVENTORY_SIZE = 27;
    private static final int TOP_POINTER_SLOT = 4;
    private static final int BOTTOM_POINTER_SLOT = 22;
    private static final int WINNING_SLOT = 13;
    private static final int TOTAL_STEPS = 30;
    private final SitakoCratesPlugin plugin;
    private final Player player;
    private final Crate crate;
    private final LootItem winningItem;
    private final Inventory inventory;
    private final AtomicBoolean finalized = new AtomicBoolean(false);
    private int step = 0;
    private int ticksUntilNextStep = 1;
    private boolean completed = false;
    private int celebrationTicks = 0;

    public RollAnimationTask(SitakoCratesPlugin plugin, Player player, Crate crate, LootItem winningItem) {
        this.plugin = plugin;
        this.player = player;
        this.crate = crate;
        this.winningItem = winningItem;
        CrateGuiHolder holder = new CrateGuiHolder(crate, CrateGuiHolder.GuiType.ROLLING);
        holder.setRollTask(this);
        Component title = MiniMessage.miniMessage().deserialize(("<gradient:#FFD700:#FFA500><bold>Rolling: </bold></gradient>" + crate.getDisplayName()));
        this.inventory = Bukkit.createInventory((InventoryHolder)holder, (int)27, (Component)title);
        holder.setInventory(this.inventory);
        this.initializeGui();
    }

    private void initializeGui() {
        this.renderBorders(false);
        this.renderPointers();
        for (int slot = 9; slot <= 17; ++slot) {
            LootItem randomItem = this.crate.selectRandomItem(this.player.getUniqueId(), this.plugin.getDataManager());
            if (randomItem == null) continue;
            this.inventory.setItem(slot, randomItem.getItemStack());
        }
    }

    private void renderBorders(boolean alternate) {
        int i;
        Material borderMat1 = alternate ? Material.GRAY_STAINED_GLASS_PANE : Material.BLACK_STAINED_GLASS_PANE;
        Material borderMat2 = alternate ? Material.BLACK_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        ItemStack pane1 = this.createGlassPane(borderMat1);
        ItemStack pane2 = this.createGlassPane(borderMat2);
        for (i = 0; i <= 8; ++i) {
            if (i == 4) continue;
            this.inventory.setItem(i, i % 2 == 0 ? pane1 : pane2);
        }
        for (i = 18; i <= 26; ++i) {
            if (i == 22) continue;
            this.inventory.setItem(i, i % 2 == 0 ? pane1 : pane2);
        }
    }

    private void highlightBorders(Material highlightMaterial) {
        int i;
        ItemStack highlight = this.createGlassPane(highlightMaterial);
        for (i = 0; i <= 8; ++i) {
            if (i == 4) continue;
            this.inventory.setItem(i, highlight);
        }
        for (i = 18; i <= 26; ++i) {
            if (i == 22) continue;
            this.inventory.setItem(i, highlight);
        }
    }

    private void renderPointers() {
        ItemStack topPointer = new ItemStack(Material.HOPPER);
        ItemMeta topMeta = topPointer.getItemMeta();
        if (topMeta != null) {
            topMeta.displayName(MiniMessage.miniMessage().deserialize("<gradient:#FFD700:#FFA500><bold>\u25bc WINNING SLOT \u25bc</bold></gradient>"));
            topPointer.setItemMeta(topMeta);
        }
        this.inventory.setItem(4, topPointer);
        ItemStack bottomPointer = new ItemStack(Material.HOPPER);
        ItemMeta bottomMeta = bottomPointer.getItemMeta();
        if (bottomMeta != null) {
            bottomMeta.displayName(MiniMessage.miniMessage().deserialize("<gradient:#FFD700:#FFA500><bold>\u25b2 WINNING SLOT \u25b2</bold></gradient>"));
            bottomPointer.setItemMeta(bottomMeta);
        }
        this.inventory.setItem(22, bottomPointer);
    }

    private ItemStack createGlassPane(Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName((Component)Component.empty());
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
        --this.ticksUntilNextStep;
        if (this.ticksUntilNextStep > 0) {
            return;
        }
        ++this.step;
        for (int slot = 9; slot < 17; ++slot) {
            this.inventory.setItem(slot, this.inventory.getItem(slot + 1));
        }
        if (this.step == 26) {
            this.inventory.setItem(17, this.winningItem.getItemStack());
        } else {
            LootItem rand = this.crate.selectRandomItem(this.player.getUniqueId(), this.plugin.getDataManager());
            this.inventory.setItem(17, rand != null ? rand.getItemStack() : new ItemStack(Material.AIR));
        }
        this.player.playSound(this.player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
        this.renderBorders(this.step % 2 == 1);
        if (this.step >= 30) {
            this.completed = true;
            Material winBorder = this.winningItem.isRare() ? Material.MAGENTA_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE;
            this.highlightBorders(winBorder);
            this.finalizeAndAward();
            return;
        }
        this.ticksUntilNextStep = this.calculateDecelerationDelay(this.step);
    }

    private int calculateDecelerationDelay(int currentStep) {
        if (currentStep <= 15) {
            return 1;
        }
        if (currentStep <= 22) {
            return 2;
        }
        if (currentStep <= 26) {
            return 3;
        }
        if (currentStep <= 28) {
            return 5;
        }
        if (currentStep == 29) {
            return 7;
        }
        return 9;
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
                for (ItemStack leftover : leftovers.values()) {
                    this.player.getWorld().dropItemNaturally(this.player.getLocation(), leftover);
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

    public boolean isFinalized() {
        return this.finalized.get();
    }
}

