package com.sitakocrates.listener;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.gui.CrateGuiHolder;
import com.sitakocrates.gui.RollAnimationTask;
import com.sitakocrates.gui.RouletteAnimationTask;
import com.sitakocrates.gui.WheelAnimationTask;
import com.sitakocrates.model.AnimationType;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import com.sitakocrates.util.CrateHeadUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;

public class CrateListener implements Listener {
    private final SitakoCratesPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final NamespacedKey crateNameKey;

    public CrateListener(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
        this.crateNameKey = new NamespacedKey(plugin, "crate_name");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;

        // Supports ANY registered crate block (stained glass, chests, barrels, shulkers, beacons, etc.)!
        Crate crate = this.plugin.getCrateManager().getCrateAt(clicked.getLocation());
        if (crate == null) return;

        Player player = event.getPlayer();
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            CrateGuiHolder.openPreview(player, crate);
            return;
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            tryOpenCrate(player, crate, clicked.getLocation(), true);
        }
    }

    private void tryOpenCrate(Player player, Crate crate, Location knockbackOrigin, boolean fromWorldClick) {
        if (crate.getLootTable().isEmpty()) {
            player.sendMessage(this.miniMessage.deserialize("<red>This crate has no rewards configured yet!</red>"));
            return;
        }
        if (crate.isNonDuplicate() && crate.isCompleted(player.getUniqueId(), this.plugin.getDataManager())) {
            player.sendMessage(this.miniMessage.deserialize("<gradient:#FFD700:#00FFAA><bold>★ CRATE COMPLETED! ★</bold></gradient> <green>You have already unlocked all rewards in this crate!</green>"));
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        boolean heldMatches = CrateHeadUtil.matchesCrateKey(plugin, held, crate);
        boolean invHasPhys = heldMatches || CrateHeadUtil.countPhysicalKeys(plugin, player, crate) > 0;
        int virtualKeys = this.plugin.getDataManager().getVirtualKeys(player.getUniqueId(), crate.getName());

        if (!invHasPhys && virtualKeys <= 0) {
            if (fromWorldClick && knockbackOrigin != null) {
                Location chestCenter = knockbackOrigin.clone().add(0.5, 0.0, 0.5);
                Vector diff = player.getLocation().toVector().subtract(chestCenter.toVector());
                Vector knockback = diff.lengthSquared() < 1.0E-4
                        ? player.getLocation().getDirection().multiply(-0.85).setY(0.4)
                        : diff.normalize().multiply(0.85).setY(0.4);
                player.setVelocity(knockback);
                Location effectLoc = knockbackOrigin.clone().add(0.5, 0.6, 0.5);
                if (effectLoc.getWorld() != null) {
                    effectLoc.getWorld().spawnParticle(Particle.SMOKE_NORMAL, effectLoc, 15, 0.3, 0.3, 0.3, 0.05);
                    effectLoc.getWorld().spawnParticle(Particle.VILLAGER_ANGRY, effectLoc, 5, 0.3, 0.3, 0.3, 0.0);
                }
            }
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
            String keyName = PlainTextComponentSerializer.plainText().serialize(crate.getKeyItem().displayName());
            Component deniedMsg = this.miniMessage.deserialize(
                    "<gradient:#FF3333:#FF8800><bold>✖ ACCESS DENIED!</bold></gradient> <red>You need a <white><key_name></white> (physical or virtual) to open this crate!</red>",
                    Placeholder.parsed("key_name", keyName));
            player.sendActionBar(deniedMsg);
            player.sendMessage(deniedMsg);
            return;
        }

        if (heldMatches) {
            held.setAmount(held.getAmount() - 1);
        } else if (invHasPhys) {
            CrateHeadUtil.consumeOnePhysicalKey(plugin, player, crate);
        } else {
            this.plugin.getDataManager().removeVirtualKeys(player.getUniqueId(), crate.getName(), 1);
            player.sendActionBar(this.miniMessage.deserialize("<green>Used 1x Virtual Key!</green>"));
        }
        launchAnimation(player, crate);
    }

    private void launchAnimation(Player player, Crate crate) {
        LootItem winningItem = crate.selectRandomItem(player.getUniqueId(), this.plugin.getDataManager());
        if (winningItem == null) {
            player.sendMessage(this.miniMessage.deserialize("<red>No available prizes remaining in this crate.</red>"));
            return;
        }
        AnimationType type = crate.getAnimationType();
        switch (type) {
            case ROULETTE -> new RouletteAnimationTask(this.plugin, player, crate, winningItem).start();
            case WHEEL -> new WheelAnimationTask(this.plugin, player, crate, winningItem).start();
            case INSTANT -> {
                if (crate.isNonDuplicate()) {
                    this.plugin.getDataManager().markUnlocked(player.getUniqueId(), crate.getName(), winningItem.getId());
                }
                winningItem.executeCommands(player);
                ItemStack stack = winningItem.getItemStack();
                if (stack.getType() != Material.AIR) {
                    HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
                    for (ItemStack drop : leftover.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    }
                }
                if (winningItem.isRare()) {
                    this.plugin.getVisualManager().playRareWinEffects(player, crate, winningItem);
                } else {
                    this.plugin.getVisualManager().playStandardWinEffects(player, crate, winningItem);
                }
            }
            default -> new RollAnimationTask(this.plugin, player, crate, winningItem).start();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Crate crate = this.plugin.getCrateManager().getCrateAt(block.getLocation());
        if (crate == null) return;

        Player player = event.getPlayer();
        if (player.hasPermission("sitakocrates.admin")) {
            if (!player.isSneaking()) {
                event.setCancelled(true);
                player.sendMessage(this.miniMessage.deserialize("<red>This block is a registered crate! Sneak-break or use <white>/crate remove</white> to remove it.</red>"));
            } else {
                this.plugin.getCrateManager().removeCrate(crate.getName());
                player.sendMessage(this.miniMessage.deserialize("<green>Crate <white><name></white> unregistered and removed.</green>",
                        Placeholder.parsed("name", crate.getName())));
            }
        } else {
            event.setCancelled(true);
            player.sendMessage(this.miniMessage.deserialize("<red>You cannot break a registered crate block!</red>"));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        // 1. Block accidental placement of Custom Player-Head Crate Keys!
        ItemStack inHand = event.getItemInHand();
        if (CrateHeadUtil.isAnyCrateKey(plugin, inHand)) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(this.miniMessage.deserialize("<red>✖ Crate Keys cannot be placed as blocks! Right-click a crate to use.</red>"));
            return;
        }

        // 2. Prevent double-chest connecting to a chest crate
        Block placed = event.getBlockPlaced();
        if (placed.getType() != Material.CHEST && placed.getType() != Material.TRAPPED_CHEST) return;
        for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block adjacent = placed.getRelative(face);
            if (adjacent.getType() == placed.getType() && this.plugin.getCrateManager().getCrateAt(adjacent.getLocation()) != null) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(this.miniMessage.deserialize("<red>You cannot connect a chest to a registered crate!</red>"));
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> this.plugin.getCrateManager().getCrateAt(block.getLocation()) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> this.plugin.getCrateManager().getCrateAt(block.getLocation()) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        Location sourceLoc = event.getSource().getLocation();
        Location destLoc = event.getDestination().getLocation();
        if (sourceLoc != null && this.plugin.getCrateManager().getCrateAt(sourceLoc) != null) {
            event.setCancelled(true);
            return;
        }
        if (destLoc != null && this.plugin.getCrateManager().getCrateAt(destLoc) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CrateGuiHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        // Screenshot 3: Right-click any reward in Preview GUI -> open/roll the crate immediately!
        if (holder.getType() == CrateGuiHolder.GuiType.PREVIEW) {
            if (event.isRightClick() && holder.getCrate() != null) {
                player.closeInventory();
                tryOpenCrate(player, holder.getCrate(), holder.getCrate().getLocation(), false);
            }
            return;
        }

        if (holder.getType() == CrateGuiHolder.GuiType.MAIN_MENU) {
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) return;
            ItemMeta meta = clicked.getItemMeta();
            if (meta == null) return;
            String crateName = meta.getPersistentDataContainer().get(this.crateNameKey, PersistentDataType.STRING);
            if (crateName == null) return;
            Crate crate = this.plugin.getCrateManager().getCrate(crateName);
            if (crate == null) return;

            if (event.isLeftClick()) {
                CrateGuiHolder.openPreview(player, crate);
                return;
            }
            if (event.isRightClick()) {
                if (event.isShiftClick()) {
                    player.closeInventory();
                    this.plugin.getMassOpenManager().executeMassOpen(player, crate, 10);
                    return;
                }
                player.closeInventory();
                tryOpenCrate(player, crate, crate.getLocation(), false);
            }
            return;
        }

        if (holder.getType() == CrateGuiHolder.GuiType.EDITOR) {
            if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getInventory().getSize()) return;
            Crate crate = holder.getCrate();
            int slot = event.getRawSlot();
            if (slot >= crate.getLootTable().size()) return;
            LootItem loot = crate.getLootTable().get(slot);
            if (event.getClick() == ClickType.DROP || event.getClick() == ClickType.CONTROL_DROP || event.getClick() == ClickType.MIDDLE) {
                crate.getLootTable().remove(slot);
                this.plugin.getCrateManager().saveCrates(true);
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 0.8f);
                CrateGuiHolder.refreshEditor(event.getInventory(), crate);
                return;
            }
            if (event.isLeftClick()) {
                loot.setRare(!loot.isRare());
                this.plugin.getCrateManager().saveCrates(true);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.4f);
                CrateGuiHolder.refreshEditor(event.getInventory(), crate);
                return;
            }
            if (event.isRightClick()) {
                if (event.isShiftClick()) {
                    loot.setChance(Math.max(0.1, loot.getChance() - 1.0));
                } else {
                    loot.setChance(loot.getChance() + 1.0);
                }
                this.plugin.getCrateManager().saveCrates(true);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
                CrateGuiHolder.refreshEditor(event.getInventory(), crate);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof CrateGuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClose(InventoryCloseEvent event) {
        InventoryHolder inventoryHolder = event.getInventory().getHolder();
        if (inventoryHolder instanceof CrateGuiHolder holder && holder.getType() == CrateGuiHolder.GuiType.ROLLING && holder.getRollTask() != null) {
            holder.getRollTask().finalizeAndAward();
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        InventoryHolder inventoryHolder = player.getOpenInventory().getTopInventory().getHolder();
        if (inventoryHolder instanceof CrateGuiHolder holder && holder.getType() == CrateGuiHolder.GuiType.ROLLING && holder.getRollTask() != null) {
            holder.getRollTask().finalizeAndAward();
        }
        if (this.plugin.getVisualManager() != null) {
            this.plugin.getVisualManager().removePlayerHolograms(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (this.plugin.getDataManager() != null) {
            List<ItemStack> pending = this.plugin.getDataManager().claimPendingRewards(player.getUniqueId());
            if (!pending.isEmpty()) {
                for (ItemStack item : pending) {
                    HashMap<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
                    for (ItemStack drop : leftovers.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    }
                }
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<gradient:#00FF5A:#FFD700><bold>[SitakoCrates]</bold></gradient> <green>You received <yellow>" + pending.size() + "</yellow> pending crate reward(s) from your previous session!</green>"));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onChunkLoad(ChunkLoadEvent event) {
        this.plugin.getVisualManager().respawnHologramForChunk(event.getChunk());
    }
}
