package onimaru.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.command.Command;
import onimaru.config.Config;
import onimaru.menu.*;
import onimaru.text.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ConfigOnAServerTest {
    public record Settings(Icon icon, String name, Map<Icon, Integer> items) { }

    public static class Plugin extends JavaPlugin {
        Config<Settings> config;
        final List<String> logged = new ArrayList<>();
        @Override public void onEnable() {
            getLogger().addHandler(new java.util.logging.Handler() {
                @Override public void publish(java.util.logging.LogRecord r) { logged.add(r.getMessage()); }
                @Override public void flush() { }
                @Override public void close() { }
            });
            var onimaru = Onimaru.start(this);
            config = onimaru.config("config.yml", new Settings(Icon.of("stone"), "One", Map.of(Icon.of("bread"), 1)));
            onimaru.command(Command.of("test", "Open the menu.").opens(v -> Menu.main("Test").item(Button.of(config.get().icon()).name(config.get().name(), Shade.AQUA)).build()).sub(Config.command("test.admin", config)));
        }
    }

    ServerMock server;
    Plugin plugin;

    @BeforeEach void start() { server = MockBukkit.mock(); plugin = MockBukkit.load(Plugin.class); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    static String words(Component c) { return c == null ? null : PlainTextComponentSerializer.plainText().serialize(c); }

    @Test void reloads() throws Exception {
        var steve = server.addPlayer("Steve");
        var file = plugin.getDataFolder().toPath().resolve("config.yml");
        steve.performCommand("test");
        var open = steve.getOpenInventory().getTopInventory();
        Files.writeString(file, "icon: dirt\nname: Two\nitems:\n  braed: 3\n  bread: 2\n  lava: 1\n");
        steve.performCommand("test reload");
        assertEquals("One", plugin.config.get().name(), "needs the permission");
        steve.nextComponentMessage();
        steve.addAttachment(plugin, "test.admin", true);
        steve.performCommand("test reload");
        assertEquals("""
            The settings have 2 problems:
              config.yml, line 4 (items.braed): Minecraft has no item called braed. Did you mean bread? "braed" is left out.
              config.yml, line 6 (items.lava): Minecraft has no item called lava. Did you mean lava_bucket? "lava" is left out.""", words(steve.nextComponentMessage()));
        assertEquals(2, plugin.logged.size(), plugin.logged.toString());
        assertEquals(Map.of(Icon.of("bread"), 2), plugin.config.get().items());
        assertSame(open, steve.getOpenInventory().getTopInventory(), "the open menu isn't opened again");
        assertTrue(Arrays.stream(open.getContents()).anyMatch(i -> i != null && i.getType() == org.bukkit.Material.DIRT), "it shows the new icon");
        Files.writeString(file, "icon: dirt\nname: Two\nitems: {}\n");
        steve.performCommand("test reload");
        assertEquals("The settings are read again.", words(steve.nextComponentMessage()));
    }
}
