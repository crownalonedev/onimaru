package onimaru.paper;

import io.papermc.paper.datacomponent.DataComponentTypes;
import onimaru.menu.*;
import onimaru.text.Shade;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

import static org.junit.jupiter.api.Assertions.*;

/** Items of Nexo, ItemsAdder and Oraxen. The three plugins are stand-ins with the real names of classes and methods. */
class CustomItemsOnAServerTest {
    enum Source {
        NEXO("Nexo", "ruby", "nexo:ruby", new com.nexomc.nexo.api.events.NexoItemsLoadedEvent()),
        ITEMSADDER("ItemsAdder", "gems:ruby", "itemsadder:gems:ruby", new dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent()),
        ORAXEN("Oraxen", "ruby", "oraxen:ruby", new io.th0rgal.oraxen.api.events.OraxenItemsLoadedEvent());

        final String plugin, id, icon;
        final Event loaded;
        Source(String plugin, String id, String icon, Event loaded) { this.plugin = plugin; this.id = id; this.icon = icon; this.loaded = loaded; }
    }

    ServerMock server;
    PlayerMock player;
    Onimaru onimaru;
    final List<String> warnings = new ArrayList<>();

    void start(Source source) {
        server = MockBukkit.mock();
        if (source != null) MockBukkit.createMockPlugin(source.plugin);
        var plugin = MockBukkit.createMockPlugin("Shop");
        plugin.getLogger().addHandler(new Handler() {
            @Override public void publish(LogRecord r) { warnings.add(r.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        onimaru = Onimaru.start(plugin);
        player = server.addPlayer();
    }

    void load(Source source, String model) { FakeItems.MODELS.put(source.id, model); server.getPluginManager().callEvent(source.loaded); }

    @AfterEach void stop() { FakeItems.MODELS.clear(); System.clearProperty(Packs.FOLDER); MockBukkit.unmock(); }

    static Screen gems(String icon) { return v -> Menu.main("Gems").item(Button.of(icon).name("Ruby", Shade.RED).onClick("to look", c -> { })).build(); }
    /** What the open menu shows. The pretend inventory forgets how items look, so that comes from the item before it went in. */
    ItemStack button() {
        var open = onimaru.menus().get(player.getUniqueId());
        var slot = open.menu.look(open.page).slots().entrySet().stream().filter(s -> s.getValue().role() == Look.Role.ITEM).findFirst().orElseThrow();
        var item = onimaru.items().item(slot.getValue());
        assertEquals(item.getType(), Objects.requireNonNull(player.getOpenInventory().getTopInventory().getItem(slot.getKey())).getType());
        return item;
    }
    String model(ItemStack item) { var key = item.getData(DataComponentTypes.ITEM_MODEL); return key == null ? null : key.asString(); }

    @ParameterizedTest @EnumSource void aButtonLooksLikeTheItemOnceItHasLoaded(Source source) {
        start(source);
        onimaru.open(player, gems(source.icon));
        assertEquals(Material.PAPER, button().getType());
        assertEquals(List.of(), warnings, "it may still come");
        load(source, "gems:ruby");
        assertEquals(Material.EMERALD, button().getType(), "the open menu shows it by itself");
        assertEquals("gems:ruby", model(button()));
        assertNull(FakeItems.name(button()), "a button never counts as the real item");
        load(source, "gems:better_ruby");
        assertEquals("gems:better_ruby", model(button()), "after a reload");
        assertEquals(List.of(), warnings);
        assertEquals(List.of(source.icon), onimaru.customItems().stream().map(Icon::id).toList());
    }

    @ParameterizedTest @EnumSource void playersCanPutThemInAndGetThem(Source source) {
        start(source);
        load(source, "gems:ruby");
        var real = Objects.requireNonNull(FakeItems.make(source.id));
        real.setAmount(7);
        var thing = onimaru.items().thing(real);
        assertEquals(source.icon, thing.icon().id());
        assertEquals("Shiny " + source.id, thing.name());
        assertEquals(7, thing.amount());
        assertTrue(thing.plain());
        real.editMeta(m -> m.displayName(net.kyori.adventure.text.Component.text("Mine")));
        assertFalse(onimaru.items().thing(real).plain());
        assertEquals("Mine", onimaru.items().thing(real).name());
        onimaru.viewer(player).give(Thing.of(source.icon, 3));
        var got = Objects.requireNonNull(player.getInventory().getItem(0));
        assertEquals(source.id, FakeItems.name(got), "the real item");
        assertEquals(3, got.getAmount());
        assertEquals("minecraft:emerald", onimaru.items().thing(new ItemStack(Material.EMERALD)).icon().id(), "a normal emerald isn't a ruby");
    }

    @ParameterizedTest @EnumSource void mistakesAreExplained(Source source) {
        start(source);
        load(source, "gems:ruby");
        var wrong = source.icon.replace("ruby", "rubi");
        onimaru.open(player, gems(wrong));
        assertEquals(Material.PAPER, button().getType());
        assertEquals(List.of(source.plugin + " has no item called " + source.id.replace("ruby", "rubi") + ". Did you mean " + source.id + "? Showing paper instead."), warnings);
        assertThrows(IllegalArgumentException.class, () -> onimaru.viewer(player).give(Thing.of(wrong, 1)));
        assertTrue(player.getInventory().isEmpty());
    }

    @Test void anOpenListGetsTheNewItems() {
        start(Source.NEXO);
        onimaru.open(player, v -> Menu.main("All").items(onimaru.customItems(), i -> Button.of(i).name(i.title(), Shade.RED).onClick("to look", c -> { })).build());
        load(Source.NEXO, "gems:ruby");
        assertEquals("nexo:ruby", onimaru.menus().get(player.getUniqueId()).menu.look(0).slots().values().stream().filter(s -> s.role() == Look.Role.ITEM).findFirst().orElseThrow().icon().id());
    }

    @Test void withoutThePlugin() {
        start(null);
        onimaru.open(player, gems("nexo:ruby"));
        onimaru.open(player, gems("gems:ruby"));
        assertEquals(List.of("nexo:ruby needs the plugin Nexo, which isn't on this server. Showing paper instead.",
            "Onimaru doesn't know where gems:ruby comes from. Items from other plugins start with nexo:, itemsadder: or oraxen:. Showing paper instead."), warnings);
        assertEquals(List.of(), onimaru.customItems());
    }

    record Settings(Icon good, Icon bad) { }

    @Test void settingsAreCheckedAgainOnceTheItemsAreThere() throws Exception {
        start(Source.NEXO);
        var file = onimaru.plugin().getDataFolder().toPath().resolve("config.yml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "good: nexo:ruby\nbad: nexo:rubi\n");
        var config = onimaru.config("config.yml", new Settings(Icon.of("stone"), Icon.of("dirt")));
        assertEquals(List.of(), warnings);
        assertEquals("nexo:rubi", config.get().bad().id());
        load(Source.NEXO, "gems:ruby");
        assertEquals("nexo:ruby", config.get().good().id());
        assertEquals("minecraft:dirt", config.get().bad().id());
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("line 2") && warnings.getFirst().contains("Did you mean ruby?"), warnings.getFirst());
    }

    @Test void itemsThatCannotBeGivenAreNoticedFirst() {
        start(Source.NEXO);
        var viewer = onimaru.viewer(player);
        assertFalse(viewer.fits(Thing.of("nexo:ruby", 1)), "not loaded yet");
        assertEquals("This server doesn't have Ruby. Please tell the server staff.", viewer.whyNot(Thing.of("nexo:ruby", 1)));
        load(Source.NEXO, "gems:ruby");
        assertTrue(viewer.fits(Thing.of("nexo:ruby", 64)));
        for (int i = 0; i < 35; i++) player.getInventory().setItem(i, new ItemStack(Material.DIRT, 64));
        assertTrue(viewer.fits(Thing.of("nexo:ruby", 60)));
        assertFalse(viewer.fits(Thing.of("nexo:ruby", 60), Thing.of("dirt", 1)), "all of it together");
        player.getInventory().setItem(3, new ItemStack(Material.DIRT, 60));
        assertTrue(viewer.fits(Thing.of("nexo:ruby", 60), Thing.of("dirt", 4)));
        assertFalse(viewer.fits(Thing.of("nexo:ruby", 60), Thing.of("dirt", 5)));
        assertEquals("Make some room in your inventory first.", viewer.whyNot(Thing.of("nexo:ruby", 60), Thing.of("dirt", 5)));
        assertNull(viewer.whyNot(Thing.of("nexo:ruby", 60), Thing.of("dirt", 4)));
    }

    @Test void settingsAcceptItemsThatHaveNotLoadedYet() {
        start(Source.NEXO);
        assertNull(onimaru.items().problem(Icon.of("nexo:ruby")));
        load(Source.NEXO, "gems:ruby");
        assertNotNull(onimaru.items().problem(Icon.of("nexo:rubi")));
    }

    @ParameterizedTest @EnumSource void looksAreSavedForPictures(Source source, @TempDir Path folder) throws Exception {
        System.setProperty(Packs.FOLDER, folder.toString());
        start(source);
        load(source, "gems:ruby");
        var saved = com.google.gson.JsonParser.parseString(Files.readString(folder.resolve(source.name().toLowerCase() + ".json"))).getAsJsonObject();
        var ruby = saved.getAsJsonObject("items").getAsJsonObject(source.icon);
        assertEquals("minecraft:emerald", ruby.get("item").getAsString());
        assertEquals("gems:ruby", ruby.get("model").getAsString());
        assertTrue(saved.getAsJsonArray("packs").get(0).getAsString().endsWith(".zip"));
    }
}
