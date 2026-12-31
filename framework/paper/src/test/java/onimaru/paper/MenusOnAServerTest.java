package onimaru.paper;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.menu.*;
import onimaru.sound.*;
import onimaru.text.*;
import org.bukkit.Material;
import org.bukkit.event.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MenusOnAServerTest {
    ServerMock server;
    PlayerMock player;
    Onimaru onimaru;
    final List<String> ran = new ArrayList<>();

    @BeforeEach void start() { server = MockBukkit.mock(); player = server.addPlayer(); onimaru = Onimaru.start(MockBukkit.createMockPlugin()); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    Button button(String name, Runnable run) { return Button.of("diamond_sword").name(name, Shade.AQUA).onClick("to try", c -> { ran.add(name); run.run(); }); }
    Screen one(Button button) { return v -> Menu.main("Test").item(button).build(); }

    InventoryClickEvent click(int slot, ClickType type) {
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        return event;
    }
    String title() { return PlainTextComponentSerializer.plainText().serialize(player.getOpenInventory().title()); }
    boolean menuOpen() { return ((PaperViewer) onimaru.viewer(player)).current() != null; }

    @Test void theMenuThePlayerSees() {
        onimaru.open(player, one(button("Sword", () -> { })));
        var top = player.getOpenInventory().getTopInventory();
        assertEquals("Test", title());
        assertEquals(45, top.getSize());
        assertEquals(Material.BLUE_STAINED_GLASS_PANE, top.getItem(0).getType());
        assertTrue(top.getItem(0).getItemMeta().isHideTooltip());
        var meta = top.getItem(22).getItemMeta();
        assertEquals("Sword", PlainTextComponentSerializer.plainText().serialize(meta.displayName()));
        assertEquals("Click to try!", PlainTextComponentSerializer.plainText().serialize(meta.lore().getLast()));
    }

    @Test void aFastDoubleClickRunsOnce() {
        onimaru.open(player, one(button("Sword", () -> { })));
        assertTrue(click(22, ClickType.LEFT).isCancelled());
        assertTrue(click(22, ClickType.LEFT).isCancelled());
        server.getScheduler().performOneTick();
        assertEquals(List.of("Sword"), ran);
        click(22, ClickType.RIGHT);
        server.getScheduler().performOneTick();
        assertEquals(2, ran.size());
    }

    @Test void nothingCanBeTakenOrPutIn() {
        onimaru.open(player, one(button("Sword", () -> { })));
        for (var type : ClickType.values()) for (int slot : new int[]{0, 22, 50, 80}) assertTrue(click(slot, type).isCancelled(), type + " on " + slot);
        var drag = new InventoryDragEvent(player.getOpenInventory(), null, new org.bukkit.inventory.ItemStack(Material.DIRT), false, Map.of(9, new org.bukkit.inventory.ItemStack(Material.DIRT)));
        server.getPluginManager().callEvent(drag);
        assertTrue(drag.isCancelled());
    }

    @Test void aClickAfterClosingDoesNothing() {
        onimaru.open(player, one(button("Sword", () -> { })));
        click(22, ClickType.LEFT);
        player.closeInventory();
        server.getScheduler().performOneTick();
        assertEquals(List.of(), ran);
    }

    @Test void aButtonThatJustChangedWaits() {
        var names = new ArrayDeque<>(List.of("First", "Second"));
        onimaru.open(player, v -> Menu.main("Test").item(button(names.size() > 1 ? names.poll() : names.peek(), () -> { })).build());
        var before = player.getOpenInventory().getTopInventory();
        onimaru.viewer(player).refresh();
        assertSame(before, player.getOpenInventory().getTopInventory());
        click(22, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertEquals(List.of(), ran);
    }

    @Test void aCrashIsLoggedAndClosesTheMenu() {
        onimaru.open(player, one(button("Sword", () -> { throw new IllegalStateException("oops"); })));
        click(22, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertFalse(menuOpen());
        assertEquals("Something went wrong. Please tell the server staff.", PlainTextComponentSerializer.plainText().serialize(player.nextComponentMessage()));
    }

    @Test void pagesTurnAndShrinkSafely() {
        var things = new ArrayList<>(java.util.stream.IntStream.range(0, 40).boxed().toList());
        onimaru.open(player, v -> Menu.main("Test").items(things, i -> button("Thing " + i, () -> { })).build());
        click(53, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertEquals(54, player.getOpenInventory().getTopInventory().getSize());
        things.subList(5, 40).clear();
        onimaru.viewer(player).refresh();
        assertEquals(45, player.getOpenInventory().getTopInventory().getSize());
    }

    @Test void anItemIsOnlyMadeOnce() {
        onimaru.open(player, one(button("Sword", () -> { })));
        int first = onimaru.items().builds();
        assertEquals(4, first);                     // blue glass, black glass, the sword and the close button
        onimaru.open(player, one(button("Sword", () -> { })));
        onimaru.open(server.addPlayer(), one(button("Sword", () -> { })));
        assertEquals(first, onimaru.items().builds());
        onimaru.theme(Theme.standard().with(Job.ACTION, Color.hex("FFFFFF"))).open(player, one(button("Sword", () -> { })));
        assertTrue(onimaru.items().builds() > first);
    }

    @Test void buttonsLeadToOtherMenusAndClose() {
        onimaru.open(player, v -> Menu.main("Start").item(Button.of("stone").name("Go", Shade.AQUA).onClick("to go", c -> c.open(one(button("Sword", () -> { }))))).build());
        click(22, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertEquals("Test", title());
        click(40, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertFalse(menuOpen());
    }

    @Test void liveMenusKeepUpUntilTheyClose() {
        int[] drawn = {0};
        onimaru.open(player, v -> Menu.main("Test").live().item(Button.of("clock").name("Wait", Shade.AQUA).details(d -> d.value("Drawn", ++drawn[0]))).build());
        server.getScheduler().performTicks(60);
        assertEquals(4, drawn[0]);
        assertTrue(PlainTextComponentSerializer.plainText().serialize(player.getOpenInventory().getTopInventory().getItem(22).lore().getLast()).endsWith("Drawn: 4"));
        player.closeInventory();
        server.getScheduler().performTicks(60);
        assertEquals(4, drawn[0]);
    }

    List<String> heard() { return player.getHeardSounds().stream().map(s -> s.getSound().replace("minecraft:", "")).toList(); }

    @Test void clicksMakeOneSoundEach() {
        onimaru.open(player, v -> Menu.main("Test").item(button("Sword", () -> { }))
            .item(Button.of("barrier").name("Locked", Shade.RED).details(d -> d.bad("Status", "Locked"))).item(Button.of("paper").name("Info", Shade.WHITE)).build());
        assertEquals(List.of("block.barrel.open"), heard());
        player.clearSounds();
        for (int slot : new int[]{21, 22, 23, 0}) { click(slot, ClickType.LEFT); server.getScheduler().performTicks(10); }
        assertEquals(List.of("block.wooden_button.click_on", "block.note_block.bass", "block.note_block.bass"), heard());
    }

    @Test void aSoundOfYourOwnReplacesTheClick() {
        onimaru.sounds(SoundSet.silent().with(Cue.CLICK, Sound.of("block.anvil.use", .3, 1)));
        onimaru.open(player, v -> Menu.main("Test").item(Button.of("stone").name("Own", Shade.AQUA).onClick("to play", c -> c.viewer().play(Sound.of("entity.cat.purr", .5, 1)))).build());
        click(22, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertEquals(List.of("entity.cat.purr"), heard());
    }

    @Test void everySoundInEverySetExists() {
        for (var set : List.of(SoundSet.soft(), SoundSet.crystal(), SoundSet.samurai())) for (var cue : Cue.values()) {
            assertFalse(set.sound(cue).notes().isEmpty());
            for (var note : set.sound(cue).notes()) assertNotNull(org.bukkit.Registry.SOUND_EVENT.get(org.bukkit.NamespacedKey.minecraft(note.id())), note.id());
        }
    }

    @Test void unknownItemsBecomePaper() {
        onimaru.open(player, v -> Menu.main("Test").item(Button.of("nexo:ruby").name("Ruby", Shade.RED)).build());
        assertEquals(Material.PAPER, player.getOpenInventory().getTopInventory().getItem(22).getType());
    }

    /** A new window flickers and is sent whole, so the same screen must stay in the one that's open. */
    @Test void changingTheAmountKeepsTheWindow() {
        onimaru.open(player, amount(1));
        var window = player.getOpenInventory().getTopInventory();
        for (int i = 0; i < 3; i++) { click(23, ClickType.LEFT); server.getScheduler().performOneTick(); }
        assertSame(window, player.getOpenInventory().getTopInventory());
        assertEquals(4, window.getItem(22).getAmount());
    }
    Screen amount(int now) {
        return v -> Menu.confirm("Buy", "Diamond", Shade.AQUA).item(Button.of(Icon.of("diamond").count(now)).name("Diamond", Shade.AQUA)).amount(now, 64, (c, next) -> c.open(amount(next)))
            .cancel("Nothing happens.", Click::close).confirm("Buy", d -> { }, "to buy", c -> { }).build();
    }

    @Test void turningThePageKeepsTheWindow() {
        onimaru.open(player, v -> Menu.main("Test").items(java.util.stream.IntStream.range(0, 40).boxed().toList(), i -> button("Thing " + i, () -> { })).build());
        var window = player.getOpenInventory().getTopInventory();
        click(53, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertSame(window, player.getOpenInventory().getTopInventory());
        assertEquals("Thing 28", PlainTextComponentSerializer.plainText().serialize(window.getItem(10).getItemMeta().displayName()));
    }

    @Test void aClosedMenuIsForgotten() {
        onimaru.open(player, one(button("Sword", () -> { })));
        onimaru.open(player, amount(1));
        assertEquals(1, onimaru.menus().size());
        player.closeInventory();
        assertEquals(0, onimaru.menus().size());
    }

    @Test void normalChestsAreLeftAlone() {
        player.openInventory(server.createInventory(null, 27));
        assertFalse(click(3, ClickType.LEFT).isCancelled());
    }

    @Test void menusCloseWithThePlugin() {
        onimaru.open(player, one(button("Sword", () -> { })));
        // Paper sends this just before a plugin turns off. The pretend server leaves it out.
        server.getPluginManager().callEvent(new org.bukkit.event.server.PluginDisableEvent(onimaru.plugin()));
        assertFalse(menuOpen());
    }
}
