package com.sitakocrates.util;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.sitakocrates.SitakoCratesPlugin;
import com.sitakocrates.model.Crate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Custom Player Head & Key helper for SitakoCrates (Paper 1.20.1).
 * Builds glowing Custom Player-Head crate keys tagged with PDC sitakocrates:crate_key
 * so they can never be accidentally placed as blocks.
 */
public final class CrateHeadUtil {

    public static final String DEFAULT_LUCKY_CUBE_HASH = "cb9c0725dccb2c2f67b4c03d1869b6643daa552081967b19a3a93ec6659ac3";
    public static final String DEFAULT_KEY_HEAD_HASH   = "56d7fdb50f14c731c727b0e0d189b6a874319fc0d79c8a099acfc77c7b2d9196";

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern HEX_HASH = Pattern.compile("^[0-9a-fA-F]{40,70}$");
    private static final String NORMAL_ALPHA = "abcdefghijklmnopqrstuvwxyz";
    private static final String SMALL_ALPHA  = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀѕᴛᴜᴠᴡxʏᴢ";

    private CrateHeadUtil() {}

    public static String toSmallCaps(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            int idx = NORMAL_ALPHA.indexOf(Character.toLowerCase(c));
            sb.append(idx >= 0 ? SMALL_ALPHA.charAt(idx) : c);
        }
        return sb.toString();
    }

    public static Component parseNoItalic(String miniMessage) {
        if (miniMessage == null || miniMessage.isEmpty()) {
            return Component.empty().decoration(TextDecoration.ITALIC, false);
        }
        return Component.empty().decoration(TextDecoration.ITALIC, false).append(MM.deserialize(miniMessage));
    }

    public static String toBase64Texture(String spec) {
        if (spec == null || spec.isBlank()) {
            spec = DEFAULT_KEY_HEAD_HASH;
        }
        String trimmed = spec.trim();
        if (trimmed.regionMatches(true, 0, "basehead-", 0, 9)) {
            trimmed = trimmed.substring(9).trim();
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + trimmed + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        if (HEX_HASH.matcher(trimmed).matches()) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + trimmed + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        return trimmed;
    }

    public static ItemStack createTexturedHead(String idSeed, String textureSpec) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            String b64 = toBase64Texture(textureSpec);
            UUID uuid = UUID.nameUUIDFromBytes(("sitakocrate_head:" + idSeed).getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = Bukkit.createProfile(uuid, "SitakoCrate");
            profile.setProperty(new ProfileProperty("textures", b64));
            skull.setPlayerProfile(profile);
            head.setItemMeta(skull);
        }
        return head;
    }

    public static NamespacedKey crateKeyTag(SitakoCratesPlugin plugin) {
        return new NamespacedKey(plugin, "crate_key");
    }

    /**
     * Creates a default glowing Custom Player-Head Crate Key tagged with PDC sitakocrates:crate_key.
     */
    public static ItemStack createDefaultHeadKey(SitakoCratesPlugin plugin, String crateName, String displayName, String accentHex, String keyTexture) {
        String accent = (accentHex != null && accentHex.startsWith("#")) ? accentHex : "#55FF55";
        ItemStack head = createTexturedHead("key_" + crateName.toLowerCase(Locale.ROOT), keyTexture);
        ItemMeta meta = head.getItemMeta();
        if (meta != null) {
            meta.displayName(parseNoItalic("<" + accent + "><bold>🗝 " + displayName + " <" + accent + ">Key</bold></" + accent + ">"));
            meta.lore(List.of(
                    parseNoItalic("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>"),
                    parseNoItalic("<gray>" + toSmallCaps("right-click the crate at spawn") + "</gray>"),
                    parseNoItalic("<gray>" + toSmallCaps("to unlock exclusive rewards!") + "</gray>"),
                    Component.empty(),
                    parseNoItalic("<" + accent + "><bold>★ " + toSmallCaps(crateName + " key") + "</bold></" + accent + ">")
            ));
            meta.addEnchant(Enchantment.LUCK, 1, true);
            for (ItemFlag flag : ItemFlag.values()) {
                meta.addItemFlags(flag);
            }
            if (plugin != null) {
                meta.getPersistentDataContainer().set(crateKeyTag(plugin), PersistentDataType.STRING, crateName.toLowerCase(Locale.ROOT));
            }
            head.setItemMeta(meta);
        }
        return head;
    }

    /**
     * Stamps an existing held item/head with the PDC sitakocrates:crate_key tag so it can never be placed as a block.
     */
    public static ItemStack tagKeyItem(SitakoCratesPlugin plugin, ItemStack item, String crateName) {
        ItemStack clone = item.clone();
        clone.setAmount(1);
        ItemMeta meta = clone.getItemMeta();
        if (meta != null && plugin != null) {
            meta.getPersistentDataContainer().set(crateKeyTag(plugin), PersistentDataType.STRING, crateName.toLowerCase(Locale.ROOT));
            clone.setItemMeta(meta);
        }
        return clone;
    }

    public static boolean isAnyCrateKey(SitakoCratesPlugin plugin, ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta != null && plugin != null && meta.getPersistentDataContainer().has(crateKeyTag(plugin), PersistentDataType.STRING)) {
            return true;
        }
        if (plugin != null && plugin.getCrateManager() != null) {
            for (Crate c : plugin.getCrateManager().getAllCrates()) {
                if (item.isSimilar(c.getKeyItem())) return true;
            }
        }
        return false;
    }

    public static boolean matchesCrateKey(SitakoCratesPlugin plugin, ItemStack item, Crate crate) {
        if (item == null || item.getType() == Material.AIR || crate == null) return false;
        if (item.isSimilar(crate.getKeyItem())) return true;
        ItemMeta meta = item.getItemMeta();
        if (meta != null && plugin != null) {
            String tagged = meta.getPersistentDataContainer().get(crateKeyTag(plugin), PersistentDataType.STRING);
            if (tagged != null && tagged.equalsIgnoreCase(crate.getName())) {
                return true;
            }
        }
        return false;
    }

    public static int countPhysicalKeys(SitakoCratesPlugin plugin, Player player, Crate crate) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (matchesCrateKey(plugin, item, crate)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    public static boolean consumeOnePhysicalKey(SitakoCratesPlugin plugin, Player player, Crate crate) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (matchesCrateKey(plugin, item, crate)) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    public static int countTotalKeys(SitakoCratesPlugin plugin, Player player, Crate crate) {
        int virt = plugin.getDataManager() != null ? plugin.getDataManager().getVirtualKeys(player.getUniqueId(), crate.getName()) : 0;
        int phys = countPhysicalKeys(plugin, player, crate);
        return virt + phys;
    }

    /**
     * Renders the Screenshot-2 style reward level indicator: e.g. level 3 -> ● - ●●●
     */
    public static String formatRewardLevelDots(int level, String accentHex) {
        String accent = (accentHex != null && accentHex.startsWith("#")) ? accentHex : "#55FF55";
        int clamped = Math.max(1, Math.min(3, level));
        StringBuilder right = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            if (i < clamped) {
                right.append("<").append(accent).append(">●</").append(accent).append(">");
            } else {
                right.append("<dark_gray>●</dark_gray>");
            }
        }
        return "<" + accent + ">●</" + accent + "> <gray>-</gray> " + right;
    }
}
