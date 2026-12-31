package onimaru.paper;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.gson.JsonParser;
import io.papermc.paper.datacomponent.DataComponentTypes;
import onimaru.menu.*;
import onimaru.text.Shade;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Player heads as buttons and as real items. Whether they stack and stay the same in an inventory is tested on a real server, because this pretend one doesn't keep skins there. */
class HeadsOnAServerTest {
    static final String SKIN = "2e10ac999703c735bf7ba6da63f9842d415c5bde07a742f96f3060e11ccfa6c6", OTHER = "ab".repeat(32);
    ServerMock server;
    PlayerMock player;
    Onimaru onimaru;

    @BeforeEach void start() { server = MockBukkit.mock(); player = server.addPlayer(); onimaru = Onimaru.start(MockBukkit.createMockPlugin()); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    ItemStack button(Icon icon) { return onimaru.items().item(Menu.main("Heads").item(Button.of(icon).name("Head", Shade.AQUA)).build().look(0).slots().get(22)); }
    /** The address in the profile, which is all the player's game looks at. */
    static String skin(ItemStack item) {
        var profile = item.getData(DataComponentTypes.PROFILE);
        if (profile == null) return null;
        return profile.properties().stream().filter(p -> p.getName().equals("textures")).findFirst().map(p -> JsonParser.parseString(new String(Base64.getDecoder().decode(p.getValue()), StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString()).orElse(null);
    }

    @Test void aButtonWithASkin() {
        assertEquals(Material.PLAYER_HEAD, button(Icon.head(SKIN)).getType());
        assertEquals("http://textures.minecraft.net/texture/" + SKIN, skin(button(Icon.head(SKIN))));
        assertNull(onimaru.items().problem(Icon.head(SKIN)));
    }

    @Test void aHeadIsKnownByItsSkin() {
        var thing = onimaru.items().thing(Heads.item(Icon.head(SKIN)));
        assertEquals("head:" + SKIN, thing.icon().id());
        assertTrue(thing.plain());
        assertEquals("minecraft:player_head", onimaru.items().thing(new ItemStack(Material.PLAYER_HEAD)).icon().id(), "a normal head stays one");
    }

    @Test void aPlayersHeadHasTheSkinTheyWearNow() {
        var icon = Icon.head(player.getUniqueId());
        assertEquals(player.getUniqueId(), Objects.requireNonNull(button(icon).getData(DataComponentTypes.PROFILE)).uuid());
        wear(SKIN);
        assertEquals("http://textures.minecraft.net/texture/" + SKIN, skin(button(icon)));
        wear(OTHER);
        assertEquals("http://textures.minecraft.net/texture/" + OTHER, skin(button(icon)));
        int builds = onimaru.items().builds();
        button(icon);
        assertEquals(builds, onimaru.items().builds(), "the same skin isn't made twice");
    }
    void wear(String skin) {
        var profile = player.getPlayerProfile();
        profile.removeProperty("textures");
        profile.setProperty(new ProfileProperty("textures", Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin + "\"}}}").getBytes(StandardCharsets.UTF_8))));
        player.setPlayerProfile(profile);
    }

    @Test void someoneWhoIsntHere() {
        var id = new UUID(7, 7);
        assertEquals(id, Objects.requireNonNull(button(Icon.head(id)).getData(DataComponentTypes.PROFILE)).uuid());
    }

    @Test void brokenHeadsFromElsewhereAreNormalHeads() {
        var strange = new ItemStack(Material.PLAYER_HEAD);
        strange.setData(DataComponentTypes.PROFILE, io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile().uuid(new UUID(1, 1)).addProperty(new ProfileProperty("textures", "bm90aGluZyBoZXJl")).build());
        assertEquals("minecraft:player_head", onimaru.items().thing(strange).icon().id());
    }
}
