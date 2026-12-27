package com.sitakocrates;

import com.sitakocrates.util.CrateHeadUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

public class SitakoCratesTest {

    @Test
    void testSmallCapsAndRewardDots() {
        assertEquals("ᴄʀᴀᴛᴇ ʀᴇᴡᴀʀᴅѕ", CrateHeadUtil.toSmallCaps("crate rewards"));
        String dots = CrateHeadUtil.formatRewardLevelDots(3, "#55FF55");
        assertTrue(dots.contains("#55FF55"));
        assertEquals(4, dots.chars().filter(c -> c == '●').count());

        Component parsed = CrateHeadUtil.parseNoItalic("<#55FF55><bold>⚡ VOTE CRATE ⚡</bold></#55FF55>");
        assertEquals("⚡ VOTE CRATE ⚡", PlainTextComponentSerializer.plainText().serialize(parsed));
    }

    @Test
    void testDefaultHeadKeyTextureEncoding() {
        String b64 = CrateHeadUtil.toBase64Texture(CrateHeadUtil.DEFAULT_KEY_HEAD_HASH);
        String decoded = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
        assertTrue(decoded.contains("textures.minecraft.net/texture/" + CrateHeadUtil.DEFAULT_KEY_HEAD_HASH));

        String cube = CrateHeadUtil.toBase64Texture(CrateHeadUtil.DEFAULT_LUCKY_CUBE_HASH);
        String decodedCube = new String(Base64.getDecoder().decode(cube), StandardCharsets.UTF_8);
        assertTrue(decodedCube.contains("textures.minecraft.net/texture/" + CrateHeadUtil.DEFAULT_LUCKY_CUBE_HASH));
    }
}
