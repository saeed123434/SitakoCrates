package com.sitakocrates.manager;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import com.sitakocrates.util.CrateHeadUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Upgraded VisualManager for SitakoCrates (Paper 1.20.1):
 *  - Per-Player Live Multi-Line Holograms (using Paper native setVisibleByDefault(false) + showEntity)
 *    showing each viewer's live total key count (Physical + Virtual), Reward Level dots, and description.
 *  - Floating Rotating Custom Player-Head Centerpiece (ItemDisplay) inside stained glass / above chests.
 *  - Swirling colored particle rings & fireworks/sound win celebrations.
 */
public class VisualManager {

    private final SitakoCratesPlugin plugin;
    private final NamespacedKey hologramKey;
    private final NamespacedKey centerpieceKey;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    // Per-crate -> (viewerUuid -> ViewerHolo)
    private final Map<String, Map<UUID, ViewerHolo>> perPlayerHolograms = new ConcurrentHashMap<>();
    // Per-crate -> floating rotating ItemDisplay centerpiece UUID
    private final Map<String, UUID> centerpieceIds = new ConcurrentHashMap<>();

    private BukkitTask visualTickTask;
    private int tickCounter = 0;

    private static class ViewerHolo {
        final UUID entityUuid;
        int lastKeyCount;
        int lastVersionHash;

        ViewerHolo(UUID entityUuid, int lastKeyCount, int lastVersionHash) {
            this.entityUuid = entityUuid;
            this.lastKeyCount = lastKeyCount;
            this.lastVersionHash = lastVersionHash;
        }
    }

    public VisualManager(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
        this.hologramKey = new NamespacedKey(plugin, "hologram");
        this.centerpieceKey = new NamespacedKey(plugin, "centerpiece");
    }

    public NamespacedKey getHologramKey() {
        return this.hologramKey;
    }

    public void startIdleParticleHelixTask() {
        if (this.visualTickTask != null && !this.visualTickTask.isCancelled()) {
            this.visualTickTask.cancel();
        }
        this.visualTickTask = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            ++this.tickCounter;
            Collection<Crate> crates = this.plugin.getCrateManager().getAllCrates();
            for (Crate crate : crates) {
                Location loc = crate.getLocation();
                World world = loc.getWorld();
                if (world == null || !loc.isWorldLoaded()) continue;
                int chunkX = loc.getBlockX() >> 4;
                int chunkZ = loc.getBlockZ() >> 4;
                if (!world.isChunkLoaded(chunkX, chunkZ)) continue;

                // Rotate floating custom player-head centerpiece smoothly every 2 ticks
                animateCenterpiece(crate, this.tickCounter);

                // Find nearby players within 24 blocks
                Collection<Player> nearbyPlayers = world.getNearbyPlayers(loc.clone().add(0.5, 0.5, 0.5), 24.0);
                if (!nearbyPlayers.isEmpty()) {
                    renderChestHelix(world, loc, crate, this.tickCounter);
                }

                // Refresh per-player live holograms every 10 ticks (0.5s) — zero spam, only updates on key-count change!
                if (this.tickCounter % 5 == 0) {
                    syncPerPlayerHolograms(crate, nearbyPlayers);
                }
            }
        }, 2L, 2L);
    }

    private void animateCenterpiece(Crate crate, int tick) {
        UUID cid = centerpieceIds.get(crate.getName().toLowerCase(Locale.ROOT));
        if (cid == null) return;
        Entity e = Bukkit.getEntity(cid);
        if (!(e instanceof ItemDisplay display) || !display.isValid()) {
            return;
        }
        float yaw = (float) ((tick * 0.09) % (Math.PI * 2.0));
        float bob = (float) (Math.sin(tick * 0.14) * 0.06);
        display.setTransformation(new Transformation(
                new Vector3f(0.0f, bob, 0.0f),
                new AxisAngle4f(yaw, 0.0f, 1.0f, 0.0f),
                new Vector3f(0.62f, 0.62f, 0.62f),
                new AxisAngle4f(0.0f, 0.0f, 1.0f, 0.0f)
        ));
    }

    private void syncPerPlayerHolograms(Crate crate, Collection<Player> nearbyPlayers) {
        String crateKey = crate.getName().toLowerCase(Locale.ROOT);
        Map<UUID, ViewerHolo> map = perPlayerHolograms.computeIfAbsent(crateKey, k -> new ConcurrentHashMap<>());
        Set<UUID> activeSet = new HashSet<>();
        for (Player p : nearbyPlayers) {
            activeSet.add(p.getUniqueId());
        }

        // Remove holograms for players who walked away or logged off
        Iterator<Map.Entry<UUID, ViewerHolo>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ViewerHolo> entry = it.next();
            if (!activeSet.contains(entry.getKey())) {
                Entity old = Bukkit.getEntity(entry.getValue().entityUuid);
                if (old != null) old.remove();
                it.remove();
            }
        }

        int versionHash = Objects.hash(crate.getDisplayName(), crate.getSubtitle(), crate.getDescription(),
                crate.getRewardLevel(), crate.getAccentColor());
        Location holoLoc = crate.getLocation().clone().add(0.5, 2.05, 0.5);
        World world = holoLoc.getWorld();
        if (world == null) return;

        for (Player player : nearbyPlayers) {
            int totalKeys = CrateHeadUtil.countTotalKeys(plugin, player, crate);
            ViewerHolo existing = map.get(player.getUniqueId());
            if (existing != null) {
                Entity ent = Bukkit.getEntity(existing.entityUuid);
                if (ent instanceof TextDisplay td && td.isValid()) {
                    if (existing.lastKeyCount != totalKeys || existing.lastVersionHash != versionHash) {
                        td.text(buildHologramComponent(crate, totalKeys));
                        existing.lastKeyCount = totalKeys;
                        existing.lastVersionHash = versionHash;
                    }
                    continue;
                } else {
                    map.remove(player.getUniqueId());
                }
            }

            // Spawn a private per-viewer TextDisplay using native Paper 1.20.1 visibility control
            Component comp = buildHologramComponent(crate, totalKeys);
            TextDisplay td = world.spawn(holoLoc, TextDisplay.class, entity -> {
                entity.setVisibleByDefault(false);
                entity.text(comp);
                entity.setBillboard(Display.Billboard.CENTER);
                entity.setShadowed(true);
                entity.setLineWidth(260);
                entity.setBackgroundColor(Color.fromARGB(110, 0, 0, 0));
                entity.setPersistent(false);
                entity.getPersistentDataContainer().set(this.hologramKey, PersistentDataType.BYTE, (byte) 1);
            });
            player.showEntity(plugin, td);
            map.put(player.getUniqueId(), new ViewerHolo(td.getUniqueId(), totalKeys, versionHash));
        }
    }

    /**
     * Builds Screenshot-2 style multi-line hologram component for a given key count.
     */
    public Component buildHologramComponent(Crate crate, int totalKeys) {
        String accent = crate.getAccentColor();
        StringBuilder mm = new StringBuilder();
        mm.append(crate.getDisplayName()).append("<newline>");
        mm.append("<gray>").append(CrateHeadUtil.toSmallCaps(crate.getSubtitle())).append("</gray><newline><newline>");

        String desc = crate.getDescription();
        if (desc != null && !desc.isBlank()) {
            String[] lines = desc.replace("\\n", "\n").split("\n");
            for (String line : lines) {
                mm.append("<white>").append(CrateHeadUtil.toSmallCaps(line.trim())).append("</white><newline>");
            }
            mm.append("<newline>");
        }

        mm.append("<white>★ ").append(CrateHeadUtil.toSmallCaps("reward level")).append(": </white>")
                .append(CrateHeadUtil.formatRewardLevelDots(crate.getRewardLevel(), accent))
                .append("<newline>");
        mm.append("<white>★ ").append(CrateHeadUtil.toSmallCaps("current keys")).append(": </white>")
                .append("<").append(accent).append("><bold>").append(totalKeys).append(" ")
                .append(CrateHeadUtil.toSmallCaps(totalKeys == 1 ? "key" : "keys"))
                .append("</bold></").append(accent).append(">");

        return miniMessage.deserialize(mm.toString());
    }

    private void renderChestHelix(World world, Location chestLoc, Crate crate, int tick) {
        double centerX = chestLoc.getBlockX() + 0.5;
        double centerZ = chestLoc.getBlockZ() + 0.5;
        double baseY = chestLoc.getBlockY();
        double radius = 0.72;
        double angle = (tick * 0.16) % (Math.PI * 2.0);
        double verticalProgress = ((tick % 40) / 40.0) * 1.15;

        Color dustColor = parseHexColor(crate.getAccentColor());
        Particle.DustOptions dust = new Particle.DustOptions(dustColor, 1.0f);

        double x1 = centerX + radius * Math.cos(angle);
        double z1 = centerZ + radius * Math.sin(angle);
        world.spawnParticle(Particle.REDSTONE, x1, baseY + 0.12 + verticalProgress, z1, 1, 0.0, 0.0, 0.0, 0.0, dust);

        double x2 = centerX + radius * Math.cos(angle + Math.PI);
        double z2 = centerZ + radius * Math.sin(angle + Math.PI);
        world.spawnParticle(Particle.END_ROD, x2, baseY + 0.12 + ((verticalProgress + 0.57) % 1.15), z2, 1, 0.0, 0.0, 0.0, 0.0);

        if (tick % 4 == 0) {
            world.spawnParticle(Particle.ENCHANTMENT_TABLE, centerX, baseY + 0.85, centerZ, 2, 0.35, 0.25, 0.35, 0.05);
        }
    }

    public void spawnHologram(Crate crate) {
        Location chestLoc = crate.getLocation();
        World world = chestLoc.getWorld();
        if (world == null || !chestLoc.isWorldLoaded()) return;
        int chunkX = chestLoc.getBlockX() >> 4;
        int chunkZ = chestLoc.getBlockZ() >> 4;
        if (!world.isChunkLoaded(chunkX, chunkZ)) return;

        removeHologram(crate);

        // Spawn floating spinning Custom Player-Head centerpiece inside tinted glass or above chests
        boolean isGlass = chestLoc.getBlock().getType().name().contains("GLASS");
        Location centerLoc = chestLoc.clone().add(0.5, isGlass ? 0.5 : 1.15, 0.5);
        ItemStack headStack = CrateHeadUtil.createTexturedHead("center_" + crate.getName(), crate.getCenterpieceTexture());
        ItemDisplay display = world.spawn(centerLoc, ItemDisplay.class, entity -> {
            entity.setItemStack(headStack);
            entity.setBillboard(Display.Billboard.FIXED);
            entity.setPersistent(false);
            entity.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(0.62f, 0.62f, 0.62f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            entity.getPersistentDataContainer().set(this.centerpieceKey, PersistentDataType.BYTE, (byte) 1);
        });
        centerpieceIds.put(crate.getName().toLowerCase(Locale.ROOT), display.getUniqueId());
        crate.setCenterpieceUuid(display.getUniqueId());

        // Immediately sync nearby players' live holograms
        syncPerPlayerHolograms(crate, world.getNearbyPlayers(chestLoc.clone().add(0.5, 0.5, 0.5), 24.0));
    }

    public void purgeHologramsNear(Location loc, double radius) {
        World world = loc.getWorld();
        if (world == null) return;
        for (Entity entity : world.getNearbyEntities(loc, radius, radius, radius)) {
            if (entity instanceof TextDisplay td && td.getPersistentDataContainer().has(this.hologramKey, PersistentDataType.BYTE)) {
                td.remove();
            } else if (entity instanceof ItemDisplay id && id.getPersistentDataContainer().has(this.centerpieceKey, PersistentDataType.BYTE)) {
                id.remove();
            }
        }
    }

    public void removeHologram(Crate crate) {
        String key = crate.getName().toLowerCase(Locale.ROOT);
        Map<UUID, ViewerHolo> map = perPlayerHolograms.remove(key);
        if (map != null) {
            for (ViewerHolo vh : map.values()) {
                Entity e = Bukkit.getEntity(vh.entityUuid);
                if (e != null) e.remove();
            }
        }
        UUID cid = centerpieceIds.remove(key);
        if (cid != null) {
            Entity e = Bukkit.getEntity(cid);
            if (e != null) e.remove();
        }
        crate.setCenterpieceUuid(null);
        Location loc = crate.getLocation();
        if (loc.getWorld() != null) {
            purgeHologramsNear(loc.clone().add(0.5, 1.2, 0.5), 2.5);
        }
        UUID legacy = crate.getHologramUuid();
        if (legacy != null) {
            Entity e = Bukkit.getEntity(legacy);
            if (e != null) e.remove();
            crate.setHologramUuid(null);
        }
    }

    public void removePlayerHolograms(UUID playerUuid) {
        for (Map<UUID, ViewerHolo> map : perPlayerHolograms.values()) {
            ViewerHolo vh = map.remove(playerUuid);
            if (vh != null) {
                Entity e = Bukkit.getEntity(vh.entityUuid);
                if (e != null) e.remove();
            }
        }
    }

    public void removeAllHolograms() {
        if (this.visualTickTask != null) {
            this.visualTickTask.cancel();
            this.visualTickTask = null;
        }
        for (Crate crate : this.plugin.getCrateManager().getAllCrates()) {
            removeHologram(crate);
        }
        perPlayerHolograms.clear();
        centerpieceIds.clear();
        for (World world : Bukkit.getWorlds()) {
            for (TextDisplay entity : world.getEntitiesByClass(TextDisplay.class)) {
                if (entity.getPersistentDataContainer().has(this.hologramKey, PersistentDataType.BYTE)) {
                    entity.remove();
                }
            }
            for (ItemDisplay entity : world.getEntitiesByClass(ItemDisplay.class)) {
                if (entity.getPersistentDataContainer().has(this.centerpieceKey, PersistentDataType.BYTE)) {
                    entity.remove();
                }
            }
        }
    }

    public void respawnHolograms() {
        for (Crate crate : this.plugin.getCrateManager().getAllCrates()) {
            spawnHologram(crate);
        }
    }

    public void respawnHologramForChunk(Chunk chunk) {
        for (Crate crate : this.plugin.getCrateManager().getAllCrates()) {
            Location loc = crate.getLocation();
            if (loc.getWorld() == null || !loc.getWorld().equals(chunk.getWorld())) continue;
            if ((loc.getBlockX() >> 4) != chunk.getX() || (loc.getBlockZ() >> 4) != chunk.getZ()) continue;
            spawnHologram(crate);
        }
    }

    public void playStandardWinEffects(Player player, Crate crate, LootItem item) {
        ItemStack stack = item.getItemStack();
        String plainItemName = PlainTextComponentSerializer.plainText().serialize(stack.displayName());
        if (plainItemName.startsWith("[") && plainItemName.endsWith("]")) {
            plainItemName = plainItemName.substring(1, plainItemName.length() - 1);
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, player.getLocation().add(0.0, 1.2, 0.0), 18, 0.5, 0.5, 0.5, 0.05);
        Component msg = this.miniMessage.deserialize(
                "<gradient:#00FF5A:#FFD700><bold>✦ CRATE WIN!</bold></gradient> <gray>You won <white><amount>x <item></white> from <crate>!</gray>",
                Placeholder.parsed("amount", String.valueOf(stack.getAmount())),
                Placeholder.parsed("item", plainItemName),
                Placeholder.component("crate", this.miniMessage.deserialize(crate.getDisplayName()))
        );
        player.sendMessage(msg);
    }

    public void playRareWinEffects(Player player, Crate crate, LootItem item) {
        ItemStack stack = item.getItemStack();
        String plainItemName = PlainTextComponentSerializer.plainText().serialize(stack.displayName());
        if (plainItemName.startsWith("[") && plainItemName.endsWith("]")) {
            plainItemName = plainItemName.substring(1, plainItemName.length() - 1);
        }
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        player.getWorld().spawnParticle(Particle.TOTEM, player.getLocation().add(0.0, 1.0, 0.0), 40, 0.6, 0.7, 0.6, 0.15);
        player.getWorld().spawnParticle(Particle.FLASH, player.getLocation().add(0.0, 1.2, 0.0), 2, 0.0, 0.0, 0.0, 0.0);

        Component broadcast = this.miniMessage.deserialize(
                "<gradient:#FFD700:#FF416C><bold>★ RARE CRATE DROP! ★</bold></gradient> <yellow><player></yellow> <gray>unlocked</gray> <gold><bold><amount>x <item></bold></gold> <gray>from</gray> <crate> <dark_gray>(<chance>%)</dark_gray>!",
                Placeholder.parsed("player", player.getName()),
                Placeholder.parsed("amount", String.valueOf(stack.getAmount())),
                Placeholder.parsed("item", plainItemName),
                Placeholder.component("crate", this.miniMessage.deserialize(crate.getDisplayName())),
                Placeholder.parsed("chance", String.format(Locale.US, "%.1f", item.getChance()))
        );
        Bukkit.broadcast(broadcast);
    }

    private static Color parseHexColor(String hex) {
        if (hex == null) return Color.LIME;
        try {
            String clean = hex.startsWith("#") ? hex.substring(1) : hex;
            int rgb = Integer.parseInt(clean, 16);
            return Color.fromRGB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
        } catch (Exception e) {
            return Color.LIME;
        }
    }
}
