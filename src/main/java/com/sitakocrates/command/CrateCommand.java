package com.sitakocrates.command;

import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.gui.CrateGuiHolder;
import com.sitakocrates.model.AnimationType;
import com.sitakocrates.model.Crate;
import com.sitakocrates.model.LootItem;
import com.sitakocrates.util.CrateHeadUtil;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class CrateCommand implements CommandExecutor, TabCompleter {

    private final SitakoCratesPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public CrateCommand(SitakoCratesPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if ((label.equalsIgnoreCase("crates") || args.length == 0) && sender instanceof Player player) {
            if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
                CrateGuiHolder.openMainMenu(player);
                return true;
            }
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("keys")) {
            handleKeys(sender, args);
            return true;
        }
        if (sub.equals("massopen")) {
            handleMassOpen(sender, args);
            return true;
        }
        if (sub.equals("menu")) {
            if (sender instanceof Player p) {
                CrateGuiHolder.openMainMenu(p);
            } else {
                sender.sendMessage(miniMessage.deserialize("<red>Only players can open the menu.</red>"));
            }
            return true;
        }
        if (!sender.hasPermission("sitakocrates.admin")) {
            sender.sendMessage(miniMessage.deserialize("<red>You do not have permission to execute this command.</red>"));
            return true;
        }
        switch (sub) {
            case "create" -> handleCreate(sender, args);
            case "additem" -> handleAddItem(sender, args);
            case "addcmd" -> handleAddCmd(sender, args);
            case "edit" -> handleEdit(sender);
            case "givekey" -> handleGiveKey(sender, args);
            case "giveall" -> handleGiveAll(sender, args);
            case "takekey" -> handleTakeKey(sender, args);
            case "setnonduplicate" -> handleSetNonDuplicate(sender, args);
            case "setanimation" -> handleSetAnimation(sender, args);
            case "setdesc" -> handleSetDesc(sender, args);
            case "setlevel" -> handleSetLevel(sender, args);
            case "setaccent" -> handleSetAccent(sender, args);
            case "sethead" -> handleSetHead(sender, args);
            case "setkeyhead" -> handleSetKeyHead(sender, args);
            case "remove" -> handleRemove(sender);
            case "reload" -> handleReload(sender);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(miniMessage.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
        sender.sendMessage(miniMessage.deserialize("<gradient:#00FF5A:#FFD700><bold>✦ SitakoCrates Commands</bold></gradient>"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/crates [menu]</yellow> <gray>- Open the SitakoCrates GUI</gray>"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/crate keys [player]</yellow> <gray>- Check virtual & physical keys</gray>"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/crate massopen <crate> <amount></yellow> <gray>- Mass open up to 50 crates</gray>"));
        if (sender.hasPermission("sitakocrates.admin")) {
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate create <name> [displayName...]</yellow> <gray>- Turn ANY targeted block (stained glass/chest/etc.) into a crate with custom Player-Head key!</gray>"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate additem <chance> [rare]</yellow> | <yellow>/crate addcmd <chance> <rare> <cmd...></yellow>"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate edit</yellow> <gray>- Open 54-slot loot editor</gray>"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate givekey <phys|virt> <crate> <player> [amt]</yellow> | <yellow>/crate giveall</yellow> | <yellow>/crate takekey</yellow>"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate setanimation <crate> <csgo|roulette|wheel|instant></yellow> | <yellow>/crate setnonduplicate <crate> <true|false></yellow>"));
            sender.sendMessage(miniMessage.deserialize("<aqua>/crate setdesc <crate> <text with \\n></aqua> | <aqua>/crate setlevel <crate> <1-3></aqua> | <aqua>/crate setaccent <crate> <#RRGGBB></aqua>"));
            sender.sendMessage(miniMessage.deserialize("<aqua>/crate sethead <crate> <texture></aqua> | <aqua>/crate setkeyhead <crate> <texture></aqua>"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/crate remove</yellow> | <yellow>/crate reload</yellow>"));
        }
        sender.sendMessage(miniMessage.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
    }

    private void handleKeys(CommandSender sender, String[] args) {
        Player target;
        if (args.length > 1) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(miniMessage.deserialize("<red>Player '<white>" + args[1] + "</white>' not found.</red>"));
                return;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            sender.sendMessage(miniMessage.deserialize("<red>Specify a player: /crate keys <player></red>"));
            return;
        }
        sender.sendMessage(miniMessage.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
        sender.sendMessage(miniMessage.deserialize("<gradient:#00FF5A:#FFD700><bold>Key Balances for " + target.getName() + ":</bold></gradient>"));
        for (Crate crate : plugin.getCrateManager().getAllCrates()) {
            int virt = plugin.getDataManager().getVirtualKeys(target.getUniqueId(), crate.getName());
            int phys = CrateHeadUtil.countPhysicalKeys(plugin, target, crate);
            if (virt <= 0 && phys <= 0) continue;
            sender.sendMessage(miniMessage.deserialize(
                    " <gray>• <crate_name><gray>: <aqua><virt> Virtual</aqua> <dark_gray>|</dark_gray> <gold><phys> Physical</gold>",
                    Placeholder.component("crate_name", miniMessage.deserialize(crate.getDisplayName())),
                    Placeholder.parsed("virt", String.valueOf(virt)),
                    Placeholder.parsed("phys", String.valueOf(phys))));
        }
        sender.sendMessage(miniMessage.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"));
    }

    private void handleMassOpen(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(miniMessage.deserialize("<red>Players only.</red>"));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate massopen <crate> <amount></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Crate not found: " + args[1] + "</red>"));
            return;
        }
        int amt;
        try {
            amt = Math.max(1, Math.min(50, Integer.parseInt(args[2])));
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize("<red>Invalid amount.</red>"));
            return;
        }
        plugin.getMassOpenManager().executeMassOpen(player, crate, amt);
    }

    private void handleCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(miniMessage.deserialize("<red>Only players can create crates.</red>"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate create <name> [displayName...]</red>"));
            return;
        }
        String crateName = args[1];
        if (plugin.getCrateManager().getCrate(crateName) != null) {
            sender.sendMessage(miniMessage.deserialize("<red>A crate named '<white>" + crateName + "</white>' already exists!</red>"));
            return;
        }
        Block targetBlock = player.getTargetBlockExact(6);
        if (targetBlock == null || targetBlock.getType() == Material.AIR) {
            sender.sendMessage(miniMessage.deserialize("<red>Look directly at ANY block (tinted glass, chest, barrel, shulker, etc.) within 6 blocks!</red>"));
            return;
        }
        if (plugin.getCrateManager().getCrateAt(targetBlock.getLocation()) != null) {
            sender.sendMessage(miniMessage.deserialize("<red>This block is already registered as a crate!</red>"));
            return;
        }
        String displayName = (args.length > 2)
                ? join(args, 2)
                : "<gradient:#55FF55:#00D26A><bold>⚡ " + crateName.toUpperCase(Locale.ROOT) + " CRATE ⚡</bold></gradient>";

        // If holding an item/custom head, tag it as the unplaceable key; if empty hand, auto-create a glowing Custom Player-Head Key!
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack keyItem;
        if (held == null || held.getType() == Material.AIR) {
            keyItem = CrateHeadUtil.createDefaultHeadKey(plugin, crateName, crateName.toUpperCase(Locale.ROOT) + " CRATE", "#55FF55", CrateHeadUtil.DEFAULT_KEY_HEAD_HASH);
            player.getInventory().addItem(keyItem.clone());
        } else {
            keyItem = CrateHeadUtil.tagKeyItem(plugin, held, crateName);
        }

        try {
            Crate crate = plugin.getCrateManager().createCrate(crateName, displayName, targetBlock.getLocation(), keyItem);
            String keyName = PlainTextComponentSerializer.plainText().serialize(crate.getKeyItem().displayName());
            sender.sendMessage(miniMessage.deserialize(
                    "<green>Registered crate <white><name></white> with custom head key <white><key></white> + live per-player hologram & floating centerpiece!</green>",
                    Placeholder.parsed("name", crate.getName()),
                    Placeholder.parsed("key", keyName)));
        } catch (IllegalArgumentException e) {
            sender.sendMessage(miniMessage.deserialize("<red>" + e.getMessage() + "</red>"));
        }
    }

    private void handleAddItem(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return;
        if (args.length < 2) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate additem <chance> [rare]</red>"));
            return;
        }
        Block targetBlock = player.getTargetBlockExact(6);
        Crate crate = targetBlock != null ? plugin.getCrateManager().getCrateAt(targetBlock.getLocation()) : null;
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Look at a registered crate block within 6 blocks!</red>"));
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) {
            sender.sendMessage(miniMessage.deserialize("<red>Hold the reward item in your main hand!</red>"));
            return;
        }
        double chance;
        try {
            chance = Double.parseDouble(args[1]);
            if (chance <= 0.0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize("<red>Invalid positive chance: " + args[1] + "</red>"));
            return;
        }
        boolean rare = args.length > 2 && Boolean.parseBoolean(args[2]);
        plugin.getCrateManager().addItemToCrate(crate, held, chance, rare);
        sender.sendMessage(miniMessage.deserialize("<green>Added <white>" + held.getAmount() + "x</white> reward to <yellow>" + crate.getName() + "</yellow> (" + chance + "% weight, Rare: " + rare + ").</green>"));
    }

    private void handleAddCmd(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return;
        if (args.length < 4) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate addcmd <chance> <rare> <command...></red>"));
            return;
        }
        Block targetBlock = player.getTargetBlockExact(6);
        Crate crate = targetBlock != null ? plugin.getCrateManager().getCrateAt(targetBlock.getLocation()) : null;
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Look at a registered crate block within 6 blocks!</red>"));
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack icon = (held != null && held.getType() != Material.AIR) ? held.clone() : new ItemStack(Material.PAPER);
        double chance;
        try {
            chance = Double.parseDouble(args[1]);
            if (chance <= 0.0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize("<red>Invalid positive chance.</red>"));
            return;
        }
        boolean rare = Boolean.parseBoolean(args[2]);
        String cmdStr = join(args, 3);
        LootItem loot = new LootItem(UUID.randomUUID().toString(), icon, chance, rare, Collections.singletonList(cmdStr));
        crate.addLootItem(loot);
        plugin.getCrateManager().saveCrates(true);
        sender.sendMessage(miniMessage.deserialize("<green>Added command reward <white>/" + cmdStr + "</white> to <yellow>" + crate.getName() + "</yellow>.</green>"));
    }

    private void handleEdit(CommandSender sender) {
        if (!(sender instanceof Player player)) return;
        Block targetBlock = player.getTargetBlockExact(6);
        Crate crate = targetBlock != null ? plugin.getCrateManager().getCrateAt(targetBlock.getLocation()) : null;
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Look at a registered crate block within 6 blocks!</red>"));
            return;
        }
        CrateGuiHolder.openEditor(player, crate);
    }

    private void handleGiveKey(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate givekey <phys|virt> <crate> <player> [amount]</red>"));
            return;
        }
        String mode = args[1].toLowerCase(Locale.ROOT);
        Crate crate = plugin.getCrateManager().getCrate(args[2]);
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Crate not found: " + args[2] + "</red>"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[3]);
        if (target == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Player not online: " + args[3] + "</red>"));
            return;
        }
        int amt = 1;
        if (args.length >= 5) {
            try { amt = Math.max(1, Integer.parseInt(args[4])); } catch (NumberFormatException ignored) {}
        }
        if (mode.startsWith("virt")) {
            plugin.getDataManager().addVirtualKeys(target.getUniqueId(), crate.getName(), amt);
            sender.sendMessage(miniMessage.deserialize("<green>Gave <aqua>" + amt + "x Virtual</aqua> key(s) for <yellow>" + crate.getName() + "</yellow> to <white>" + target.getName() + "</white>.</green>"));
        } else {
            ItemStack key = CrateHeadUtil.tagKeyItem(plugin, crate.getKeyItem(), crate.getName());
            key.setAmount(amt);
            HashMap<Integer, ItemStack> drop = target.getInventory().addItem(key);
            for (ItemStack left : drop.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), left);
            }
            sender.sendMessage(miniMessage.deserialize("<green>Gave <gold>" + amt + "x Physical Head</gold> key(s) for <yellow>" + crate.getName() + "</yellow> to <white>" + target.getName() + "</white>.</green>"));
        }
    }

    private void handleGiveAll(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate giveall <phys|virt> <crate> [amount]</red>"));
            return;
        }
        String mode = args[1].toLowerCase(Locale.ROOT);
        Crate crate = plugin.getCrateManager().getCrate(args[2]);
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>"));
            return;
        }
        int amt = 1;
        if (args.length >= 4) {
            try { amt = Math.max(1, Integer.parseInt(args[3])); } catch (NumberFormatException ignored) {}
        }
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (mode.startsWith("virt")) {
                plugin.getDataManager().addVirtualKeys(target.getUniqueId(), crate.getName(), amt);
            } else {
                ItemStack key = CrateHeadUtil.tagKeyItem(plugin, crate.getKeyItem(), crate.getName());
                key.setAmount(amt);
                HashMap<Integer, ItemStack> leftover = target.getInventory().addItem(key);
                for (ItemStack d : leftover.values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), d);
                }
            }
        }
        Bukkit.broadcast(miniMessage.deserialize("<gradient:#00FF5A:#FFD700><bold>★ KEY ALL!</bold></gradient> <green>Everyone received <yellow>" + amt + "x</yellow> key(s) for </green>" + crate.getDisplayName() + "<green>!</green>"));
    }

    private void handleTakeKey(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate takekey <phys|virt> <crate> <player> [amount]</red>"));
            return;
        }
        String mode = args[1].toLowerCase(Locale.ROOT);
        Crate crate = plugin.getCrateManager().getCrate(args[2]);
        Player target = Bukkit.getPlayerExact(args[3]);
        if (crate == null || target == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Invalid crate or player.</red>"));
            return;
        }
        int amt = 1;
        if (args.length >= 5) {
            try { amt = Math.max(1, Integer.parseInt(args[4])); } catch (NumberFormatException ignored) {}
        }
        if (mode.startsWith("virt")) {
            plugin.getDataManager().removeVirtualKeys(target.getUniqueId(), crate.getName(), amt);
        } else {
            for (int i = 0; i < amt; i++) {
                if (!CrateHeadUtil.consumeOnePhysicalKey(plugin, target, crate)) break;
            }
        }
        sender.sendMessage(miniMessage.deserialize("<yellow>Removed up to " + amt + " key(s) from " + target.getName() + ".</yellow>"));
    }

    private void handleSetNonDuplicate(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setnonduplicate <crate> <true|false></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setNonDuplicate(Boolean.parseBoolean(args[2]));
        plugin.getCrateManager().saveCrates(true);
        sender.sendMessage(miniMessage.deserialize("<green>Non-duplicate mode for <yellow>" + crate.getName() + "</yellow> set to <white>" + crate.isNonDuplicate() + "</white>.</green>"));
    }

    private void handleSetAnimation(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setanimation <crate> <csgo|roulette|wheel|instant></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setAnimationType(AnimationType.fromString(args[2]));
        plugin.getCrateManager().saveCrates(true);
        sender.sendMessage(miniMessage.deserialize("<green>Animation for <yellow>" + crate.getName() + "</yellow> set to <aqua>" + crate.getAnimationType().name() + "</aqua>.</green>"));
    }

    private void handleSetDesc(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setdesc <crate> <description (use \\n for new line)></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setDescription(join(args, 2));
        plugin.getCrateManager().saveCrates(true);
        plugin.getVisualManager().spawnHologram(crate);
        sender.sendMessage(miniMessage.deserialize("<green>Updated hologram description for <yellow>" + crate.getName() + "</yellow>!</green>"));
    }

    private void handleSetLevel(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setlevel <crate> <1|2|3></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        try {
            crate.setRewardLevel(Integer.parseInt(args[2]));
            plugin.getCrateManager().saveCrates(true);
            plugin.getVisualManager().spawnHologram(crate);
            sender.sendMessage(miniMessage.deserialize("<green>Updated Reward Level for <yellow>" + crate.getName() + "</yellow> to " + CrateHeadUtil.formatRewardLevelDots(crate.getRewardLevel(), crate.getAccentColor()) + "</green>"));
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize("<red>Level must be 1, 2, or 3.</red>"));
        }
    }

    private void handleSetAccent(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[2].matches("^#[0-9a-fA-F]{6}$")) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setaccent <crate> <#RRGGBB> (e.g. #55FF55, #FFD700, #00D2FF)</red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setAccentColor(args[2]);
        plugin.getCrateManager().saveCrates(true);
        plugin.getVisualManager().spawnHologram(crate);
        sender.sendMessage(miniMessage.deserialize("<green>Updated accent color for <yellow>" + crate.getName() + "</yellow> to <" + args[2] + ">" + args[2] + "</" + args[2] + ">!</green>"));
    }

    private void handleSetHead(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate sethead <crate> <hash|url|base64></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setCenterpieceTexture(args[2]);
        plugin.getCrateManager().saveCrates(true);
        plugin.getVisualManager().spawnHologram(crate);
        sender.sendMessage(miniMessage.deserialize("<green>Updated floating centerpiece head for <yellow>" + crate.getName() + "</yellow>!</green>"));
    }

    private void handleSetKeyHead(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize("<red>Usage: /crate setkeyhead <crate> <hash|url|base64></red>"));
            return;
        }
        Crate crate = plugin.getCrateManager().getCrate(args[1]);
        if (crate == null) { sender.sendMessage(miniMessage.deserialize("<red>Crate not found.</red>")); return; }
        crate.setKeyTexture(args[2]);
        ItemStack newKey = CrateHeadUtil.createDefaultHeadKey(plugin, crate.getName(),
                PlainTextComponentSerializer.plainText().serialize(miniMessage.deserialize(crate.getDisplayName())),
                crate.getAccentColor(), args[2]);
        crate.setKeyItem(newKey);
        plugin.getCrateManager().saveCrates(true);
        sender.sendMessage(miniMessage.deserialize("<green>Updated Custom Player-Head Key texture for <yellow>" + crate.getName() + "</yellow>!</green>"));
    }

    private void handleRemove(CommandSender sender) {
        if (!(sender instanceof Player player)) return;
        Block targetBlock = player.getTargetBlockExact(6);
        Crate crate = targetBlock != null ? plugin.getCrateManager().getCrateAt(targetBlock.getLocation()) : null;
        if (crate == null) {
            sender.sendMessage(miniMessage.deserialize("<red>Look at a registered crate block within 6 blocks!</red>"));
            return;
        }
        plugin.getCrateManager().removeCrate(crate.getName());
        sender.sendMessage(miniMessage.deserialize("<green>Removed crate <yellow>" + crate.getName() + "</yellow> and its hologram/centerpiece.</green>"));
    }

    private void handleReload(CommandSender sender) {
        plugin.getVisualManager().removeAllHolograms();
        plugin.getDataManager().loadData();
        plugin.getCrateManager().loadCrates();
        plugin.getVisualManager().respawnHolograms();
        plugin.getVisualManager().startIdleParticleHelixTask();
        sender.sendMessage(miniMessage.deserialize("<green>Reloaded SitakoCrates (<yellow>" + plugin.getCrateManager().getAllCrates().size() + "</yellow> crates)!</green>"));
    }

    private static String join(String[] args, int from) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < args.length; i++) {
            if (i > from) sb.append(' ');
            sb.append(args[i]);
        }
        return sb.toString();
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("menu", "keys", "massopen"));
            if (sender.hasPermission("sitakocrates.admin")) {
                subs.addAll(Arrays.asList("create", "additem", "addcmd", "edit", "givekey", "giveall", "takekey",
                        "setnonduplicate", "setanimation", "setdesc", "setlevel", "setaccent", "sethead", "setkeyhead", "remove", "reload"));
            }
            return filter(subs, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (sub.equals("givekey") || sub.equals("giveall") || sub.equals("takekey")) {
                return filter(Arrays.asList("phys", "virt"), args[1]);
            }
            if (sub.equals("massopen") || sub.startsWith("set")) {
                return filter(crateNames(), args[1]);
            }
            if (sub.equals("keys")) {
                return filter(playerNames(), args[1]);
            }
        }
        if (args.length == 3) {
            if (sub.equals("givekey") || sub.equals("giveall") || sub.equals("takekey")) {
                return filter(crateNames(), args[2]);
            }
            if (sub.equals("setanimation")) {
                return filter(Arrays.asList("csgo", "roulette", "wheel", "instant"), args[2]);
            }
            if (sub.equals("setnonduplicate")) {
                return filter(Arrays.asList("true", "false"), args[2]);
            }
            if (sub.equals("setlevel")) {
                return filter(Arrays.asList("1", "2", "3"), args[2]);
            }
            if (sub.equals("setaccent")) {
                return filter(Arrays.asList("#55FF55", "#FFD700", "#00D2FF", "#FF416C", "#C471F5"), args[2]);
            }
        }
        if (args.length == 4 && (sub.equals("givekey") || sub.equals("takekey"))) {
            return filter(playerNames(), args[3]);
        }
        return Collections.emptyList();
    }

    private List<String> crateNames() {
        List<String> list = new ArrayList<>();
        for (Crate c : plugin.getCrateManager().getAllCrates()) list.add(c.getName());
        return list;
    }

    private List<String> playerNames() {
        List<String> list = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
        return list;
    }

    private static List<String> filter(List<String> list, String prefix) {
        String low = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String s : list) {
            if (s.toLowerCase(Locale.ROOT).startsWith(low)) out.add(s);
        }
        return out;
    }
}
