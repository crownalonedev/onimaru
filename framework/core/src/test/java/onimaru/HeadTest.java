package onimaru;

import onimaru.menu.Icon;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Player heads as icons. */
class HeadTest {
    static final String SKIN = "2e10ac999703c735bf7ba6da63f9842d415c5bde07a742f96f3060e11ccfa6c6", ADDRESS = "http://textures.minecraft.net/texture/" + SKIN;
    static final String VALUE = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"" + ADDRESS + "\"}}}").getBytes(StandardCharsets.UTF_8));

    @Test void aSkinCanBeWrittenInEveryWayWebsitesShowIt() {
        for (var written : new String[]{SKIN, ADDRESS, ADDRESS.replace("http:", "https:"), VALUE, " " + VALUE + "\n"}) assertEquals("head:" + SKIN, Icon.head(written).id(), written);
        assertEquals("Player Head", Icon.head(SKIN).title());
        assertEquals("head:" + SKIN, Icon.of("head:" + SKIN).count(3).shiny().id());
    }

    @ParameterizedTest @ValueSource(strings = {"", "Notch", "head", "http://example.com/texture/2e10ac999703c735bf7ba6da63f9842d415c5bde07a742f96f3060e11ccfa6c6", "bm90aGluZyBoZXJl"})
    void anythingElseIsExplained(String written) {
        var wrong = assertThrows(IllegalArgumentException.class, () -> Icon.head(written));
        assertTrue(wrong.getMessage().contains("isn't a skin"), wrong.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Icon.of("head:" + written));
    }

    @Test void aPlayersOwnHead() {
        var id = new UUID(1, 2);
        assertEquals("player:" + id, Icon.head(id).id());
        assertEquals("Player Head", Icon.head(id).title());
        assertThrows(IllegalArgumentException.class, () -> Icon.of("player:Notch"));
    }
}
