package onimaru.paper;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.command.Arg;
import onimaru.menu.*;
import onimaru.text.*;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.*;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** The pretend server sends clicks but doesn't move items, so tests move them after asking whether the game would be allowed to. */
class PuttingAndAskingOnAServerTest {
    static final int OPEN = 20, BUTTON = 41, OWN = 50;
    ServerMock server;
    PlayerMock player;
    JavaPlugin plugin;
    Onimaru onimaru;
    final List<Thing> taken = new ArrayList<>();
    Consumer<Click> confirm = c -> { taken.addAll(c.take()); c.refresh(); };

    @BeforeEach void start() { server = MockBukkit.mock(); player = server.addPlayer("Steve"); plugin = MockBukkit.createMockPlugin(); onimaru = Onimaru.start(plugin); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    Screen box() {
        return v -> {
            var menu = Menu.put("Box", Shade.GREEN).slots(7).only(t -> !t.icon().name().equals("dirt"), "No dirt.").cancel("Back.", Click::close);
            int amount = v.things().stream().mapToInt(Thing::amount).sum();
            if (amount == 0) menu.blocked("Empty", d -> d.about("Put something in.")); else menu.confirm("Take " + amount, d -> { }, "to take", c -> confirm.accept(c));
            return menu.build();
        };
    }
    Inventory top() { return player.getOpenInventory().getTopInventory(); }
    PaperViewer viewer() { return (PaperViewer) onimaru.viewer(player); }
    static ItemStack diamonds(int amount) { return new ItemStack(Material.DIAMOND, amount); }
    int owned() { return Arrays.stream(player.getInventory().getStorageContents()).filter(i -> i != null && i.getType() == Material.DIAMOND).mapToInt(ItemStack::getAmount).sum(); }
    int dropped() { return player.getWorld().getEntitiesByClass(Item.class).stream().filter(i -> i.getItemStack().getType() == Material.DIAMOND).mapToInt(i -> i.getItemStack().getAmount()).sum(); }
    String name(int slot) { return PlainTextComponentSerializer.plainText().serialize(top().getItem(slot).getItemMeta().displayName()); }
    void tick() { server.getScheduler().performOneTick(); }
    void settle() throws InterruptedException { tick(); Thread.sleep(160); }

    boolean allowed(int slot, ClickType type, InventoryAction action) { return allowed(slot, type, action, -1); }
    boolean allowed(int slot, ClickType type, InventoryAction action, int key) {
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER, slot, type, action, key);
        server.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }
    boolean dragged(ItemStack item, Integer... slots) {
        var to = new HashMap<Integer, ItemStack>();
        for (int s : slots) to.put(s, item.asOne());
        var event = new InventoryDragEvent(player.getOpenInventory(), null, item, false, to);
        server.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }
    void open() { onimaru.open(player, box()); }

    @Test void onlyOpenSlotsMove() {
        open();
        player.setItemOnCursor(diamonds(3));
        assertTrue(allowed(OPEN, ClickType.LEFT, InventoryAction.PLACE_ALL));
        assertTrue(allowed(OWN, ClickType.LEFT, InventoryAction.PLACE_ALL));
        for (int slot : new int[]{0, 10, BUTTON, 39}) for (var type : ClickType.values()) assertFalse(allowed(slot, type, InventoryAction.PLACE_ALL), type + " on " + slot);
        assertFalse(allowed(OPEN, ClickType.DOUBLE_CLICK, InventoryAction.COLLECT_TO_CURSOR), "would gather the buttons too");
        assertFalse(allowed(OWN, ClickType.DOUBLE_CLICK, InventoryAction.COLLECT_TO_CURSOR));
        tick();
        open();
        assertTrue(dragged(diamonds(3), 19, 20, 46));
        assertFalse(dragged(diamonds(3), 19, 28));
        assertTrue(dragged(diamonds(3), 46, 47));
    }

    @Test void unwantedItemsStayOutHoweverTheyArePutIn() {
        open();
        var dirt = new ItemStack(Material.DIRT, 5);
        player.setItemOnCursor(dirt);
        assertFalse(allowed(OPEN, ClickType.LEFT, InventoryAction.PLACE_ALL));
        assertEquals("No dirt.", PlainTextComponentSerializer.plainText().serialize(player.nextActionBar()));
        assertFalse(dragged(dirt, 19, 20));
        player.setItemOnCursor(null);
        player.getInventory().setItem(2, dirt);
        assertFalse(allowed(OPEN, ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP, 2));
        player.getInventory().setItemInOffHand(dirt);
        assertFalse(allowed(OPEN, ClickType.SWAP_OFFHAND, InventoryAction.HOTBAR_SWAP));
        player.getInventory().setItem(5, dirt);                                                             // where the pretend server looks for slot 50
        assertFalse(allowed(OWN, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY));
        player.getInventory().setItem(5, diamonds(5));
        assertTrue(allowed(OWN, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY));
        top().setItem(OPEN, dirt);                                                                          // as a bundle can
        tick();
        assertNull(top().getItem(OPEN));
        assertEquals(15, Arrays.stream(player.getInventory().getContents()).filter(i -> i != null && i.getType() == Material.DIRT).mapToInt(ItemStack::getAmount).sum());
    }

    @Test void theMenuFollowsWhatIsPutIn() throws Exception {
        open();
        var window = top();
        assertEquals("Empty", name(BUTTON));
        player.setItemOnCursor(diamonds(3));
        assertTrue(allowed(OPEN, ClickType.LEFT, InventoryAction.PLACE_ALL));
        top().setItem(OPEN, diamonds(3));
        player.setItemOnCursor(null);
        settle();
        assertSame(window, top());
        assertEquals("Take 3", name(BUTTON));
        assertEquals(3, top().getItem(OPEN).getAmount());
        allowed(BUTTON, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        assertFalse(allowed(OPEN, ClickType.LEFT, InventoryAction.PICKUP_ALL), "nothing moves while the button is being handled");
        tick();
        assertEquals(3, taken.getFirst().amount());
        assertNull(top().getItem(OPEN));
        assertEquals("Empty", name(BUTTON));
        player.closeInventory();
        assertEquals(0, owned() + dropped());
    }

    @Test void closingGivesEverythingBackOnce() {
        open();
        top().setItem(OPEN, diamonds(7));
        top().setItem(OPEN + 1, diamonds(64));
        player.closeInventory();
        assertEquals(71, owned());
        open();
        top().setItem(OPEN, diamonds(1));
        viewer().open(v -> Menu.main("Other").item(Button.of("stone").name("Stone", Shade.GRAY)).build());
        assertEquals(72, owned());
        player.closeInventory();
        assertEquals(72, owned() + dropped());
    }

    @Test void aFullInventoryDropsTheRest() {
        open();
        top().setItem(OPEN, diamonds(7));
        for (int i = 0; i < player.getInventory().getSize(); i++) player.getInventory().setItem(i, new ItemStack(Material.STONE, 64));
        assertThrows(org.opentest4j.TestAbortedException.class, player::closeInventory, "the pretend server drops items, but they can't have an owner there");
        assertEquals(0, owned());
        assertEquals(7, dropped());
    }

    @Test void stoppingThePluginGivesBack() {
        open();
        top().setItem(OPEN, diamonds(7));
        server.getPluginManager().callEvent(new PluginDisableEvent(plugin));
        assertEquals(7, owned());
    }

    @SuppressWarnings("removal") PlayerDeathEvent death(boolean keep) {
        var event = new PlayerDeathEvent(player, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(), new ArrayList<>(), 0, 0, 0, 0, "", false);
        event.setKeepInventory(keep);
        return event;
    }

    @Test void dyingDropsThemWithTheRest() {
        open();
        top().setItem(OPEN, diamonds(7));
        var cursed = diamonds(1);
        cursed.addUnsafeEnchantment(Enchantment.VANISHING_CURSE, 1);
        top().setItem(OPEN + 1, cursed);
        var event = death(false);
        server.getPluginManager().callEvent(event);
        assertEquals(List.of(diamonds(7)), event.getDrops());
        player.closeInventory();
        assertEquals(0, owned() + dropped());
        open();
        top().setItem(OPEN, diamonds(7));
        event = death(true);
        server.getPluginManager().callEvent(event);
        assertEquals(List.of(), event.getDrops());
        assertEquals(7, owned());
        open();
        top().setItem(OPEN, diamonds(2));
        event = death(false);
        event.setCancelled(true);
        server.getPluginManager().callEvent(event);
        assertEquals(2, top().getItem(OPEN).getAmount(), "they didn't die");
    }

    @Test void aCrashGivesBackWhatWasTaken() throws Exception {
        confirm = c -> { c.take(); throw new IllegalStateException("oops"); };
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().refresh();
        settle();
        allowed(BUTTON, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        tick();
        assertEquals(7, owned());
        confirm = c -> { c.viewer().give(c.take()); throw new IllegalStateException("oops"); };
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().refresh();
        settle();
        allowed(BUTTON, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        tick();
        assertEquals(14, owned(), "not twice");
        confirm = c -> { c.take(); c.viewer().give(Thing.of("nexo:ruby", 1)); };
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().refresh();
        settle();
        allowed(BUTTON, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        tick();
        assertEquals(21, owned(), "the item to give isn't on the server");
    }

    @Test void aNewWindowKeepsThem() {
        var title = new String[]{"One"};
        onimaru.open(player, v -> Menu.put(title[0], Shade.GREEN).slots(title[0].equals("Two") ? 1 : 3).cancel("Back.", Click::close).blocked("No", d -> { }).build());
        top().setItem(21, diamonds(1));
        top().setItem(22, diamonds(2));
        title[0] = "Two";
        viewer().refresh();
        assertEquals(2, top().getItem(22).getAmount());
        assertNotEquals(Material.DIAMOND, top().getItem(21).getType());
        assertEquals(1, owned());
        player.closeInventory();
        assertEquals(3, owned());
    }

    @Test void whatAThingSays() {
        var sword = new ItemStack(Material.DIAMOND_SWORD);
        assertTrue(onimaru.items().thing(sword).plain());
        assertEquals("Diamond Sword", onimaru.items().thing(sword).name());
        sword.editMeta(m -> m.displayName(net.kyori.adventure.text.Component.text("Moonlight")));
        assertFalse(onimaru.items().thing(sword).plain());
        assertEquals("Moonlight", onimaru.items().thing(sword).name());
        assertSame(sword, onimaru.items().thing(sword).as(ItemStack.class));
        assertThrows(IllegalStateException.class, () -> Thing.of("stone", 1).as(ItemStack.class));
        viewer().give(Thing.of("diamond", 100), onimaru.items().thing(sword));
        assertEquals(100, owned());
        assertTrue(player.getInventory().contains(sword));
    }

    @Test void repairingAndRenamingKeepTheRest() {
        var sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.editMeta(org.bukkit.inventory.meta.Damageable.class, m -> m.setDamage(1561 / 2));
        sword.addEnchantment(Enchantment.SHARPNESS, 3);
        var thing = onimaru.items().thing(sword);
        assertEquals(.5, thing.wear(), .001);
        viewer().give(thing.worn(0).named("<red>Moon"));
        var got = Objects.requireNonNull(player.getInventory().getItem(0));
        assertEquals(0, ((org.bukkit.inventory.meta.Damageable) got.getItemMeta()).getDamage());
        assertEquals(3, got.getEnchantmentLevel(Enchantment.SHARPNESS));
        assertEquals("<red>Moon", PlainTextComponentSerializer.plainText().serialize(got.getItemMeta().displayName()));
        assertEquals(1561 / 2, ((org.bukkit.inventory.meta.Damageable) sword.getItemMeta()).getDamage(), "a copy");
        viewer().give(onimaru.items().thing(diamonds(64)).count(5));
        assertEquals(5, owned());
        assertEquals(0, onimaru.items().thing(diamonds(1)).wear());
        viewer().give(onimaru.items().thing(diamonds(1)).worn(.5));
        assertEquals(6, owned());
    }

    @Test void oneFromAStackCanBePutIn() {
        onimaru.open(player, v -> Menu.put("One", Shade.GREEN).slots(1).only(t -> t.amount() == 1, "One at a time.").cancel("Back.", Click::close).blocked("No", d -> { }).build());
        player.setItemOnCursor(diamonds(9));
        assertFalse(allowed(22, ClickType.LEFT, InventoryAction.PLACE_ALL));
        assertTrue(allowed(22, ClickType.RIGHT, InventoryAction.PLACE_ONE));
        top().setItem(22, diamonds(2));
        tick();
        assertNull(top().getItem(22), "two went in one by one");
        assertEquals(2, owned());
    }

    // Typed answers

    final List<Ask.Box> boxes = new ArrayList<>();
    final List<Consumer<String>> answers = new ArrayList<>();
    final List<String> names = new ArrayList<>();
    void watch() { onimaru.asking().display = (who, box, answer) -> { boxes.add(box); answers.add(answer); }; }
    Ask<String> rename() { return Ask.of("Rename Home", Shade.ORANGE, Arg.text("name")).start("Home").most(8).check((v, n) -> n.equals("Taken") ? "You already have that one." : null).then((v, n) -> names.add(n)); }
    Screen homes() { return v -> Menu.main("Homes").item(Button.of("red_bed").name(names.isEmpty() ? "Home" : names.getLast(), Shade.ORANGE).onClick("to rename", c -> c.ask(rename()))).build(); }

    @Test void anAnswerComesBackToTheMenu() {
        watch();
        onimaru.open(player, homes());
        allowed(22, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        tick();
        assertNull(viewer().current(), "the menu makes room");
        assertEquals("Home", boxes.getFirst().start());
        answers.getFirst().accept("  Cas\u00A7tle\n ");
        assertEquals(List.of("Castle"), names);
        assertEquals("Castle", name(22));
        answers.getFirst().accept("Again");
        assertEquals(List.of("Castle"), names, "each box works once");
    }

    @Test void mistakesShowTheBoxAgain() {
        watch();
        viewer().ask(rename());
        for (var wrong : List.of("", "far too long", "Taken")) answers.getLast().accept(wrong);
        assertEquals(Arrays.asList(null, "Type the name first.", "That's too long. Use 8 letters at most.", "You already have that one."), boxes.stream().map(b -> b.wrong() == null ? null : b.wrong().plain()).toList());
        assertEquals("Taken", boxes.getLast().start());
        answers.getLast().accept("Castle");
        assertEquals(List.of("Castle"), names);
        assertNull(viewer().current(), "there was no menu to go back to");
    }

    @Test void cancelingAndMovingOn() {
        watch();
        onimaru.open(player, homes());
        viewer().ask(rename());
        answers.getLast().accept(null);
        assertNotNull(viewer().current());
        viewer().ask(rename());
        onimaru.open(player, box());
        answers.getLast().accept("Late");
        assertEquals(List.of(), names, "another menu took its place");
        viewer().ask(rename());
        player.disconnect();
        answers.getLast().accept("Late");
        assertEquals(List.of(), names);
    }

    /** Puts 7 diamonds in, and asks. */
    void askWithDiamonds(Ask<?> ask) {
        watch();
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().ask(ask);
        assertEquals(0, owned() + dropped(), "they wait");
        assertNull(viewer().current());
    }
    Ask<String> name(java.util.function.BiConsumer<Viewer, String> then) { return Ask.of("Name", Shade.AQUA, Arg.text("name")).then(then); }

    @Test void itemsWaitForTheAnswer() {
        askWithDiamonds(name((v, n) -> { taken.addAll(v.take()); names.add(n); }));
        answers.getLast().accept("");
        answers.getLast().accept("Moon");
        assertEquals(7, taken.getFirst().amount());
        assertEquals("Empty", name(BUTTON));
        assertEquals(0, owned() + dropped());
    }

    @Test void itemsAreBackInTheirSlotsAfterCanceling() {
        askWithDiamonds(name((v, n) -> { }));
        answers.getLast().accept(null);
        assertEquals(7, top().getItem(OPEN).getAmount());
        assertEquals("Take 7", name(BUTTON));
        assertEquals(0, owned());
    }

    @Test void aSecondQuestionKeepsThemWaiting() {
        askWithDiamonds(name((v, first) -> v.ask(name((w, second) -> names.add(first + second + w.things().getFirst().amount())))));
        answers.getLast().accept("A");
        assertEquals(0, owned() + dropped());
        answers.getLast().accept("B");
        assertEquals(List.of("AB7"), names);
        assertEquals(7, top().getItem(OPEN).getAmount(), "back where they came from");
    }

    @Test void itemsNeverStayBehindWithoutAnAnswer() {
        askWithDiamonds(name((v, n) -> { }));
        player.disconnect();
        assertEquals(7, owned(), "they left");
        answers.getLast().accept("Late");
        assertEquals(7, owned());
        askWithDiamondsKeeping(7, name((v, n) -> { }));
        player.openInventory(server.createInventory(null, 9));
        assertEquals(14, owned(), "another plugin opened a chest");
        askWithDiamondsKeeping(14, name((v, n) -> v.close()));
        answers.getLast().accept("Done");
        assertEquals(21, owned(), "nobody took them");
        askWithDiamondsKeeping(21, name((v, n) -> v.open(w -> Menu.main("Other").item(Button.of("stone").name("Stone", Shade.GRAY)).build())));
        answers.getLast().accept("Done");
        assertEquals(28, owned(), "another menu opened");
        askWithDiamondsKeeping(28, name((v, n) -> { v.take(); throw new IllegalStateException("oops"); }));
        answers.getLast().accept("Done");
        assertEquals(35, owned(), "a crash");
    }
    void askWithDiamondsKeeping(int had, Ask<?> ask) {
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().ask(ask);
        assertEquals(had, owned());
    }

    @Test void dyingWhileTypingDropsThem() {
        askWithDiamonds(name((v, n) -> { }));
        var event = death(false);
        server.getPluginManager().callEvent(event);
        assertEquals(List.of(diamonds(7)), event.getDrops());
        answers.getLast().accept("Late");
        assertEquals(0, owned());
    }

    @Test void takingBeforeAskingIsStopped() throws Exception {
        watch();
        confirm = c -> { c.take(); c.ask(name((v, n) -> { })); };
        open();
        top().setItem(OPEN, diamonds(7));
        viewer().refresh();
        settle();
        allowed(BUTTON, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        tick();
        assertEquals(List.of(), boxes);
        assertEquals(7, owned());
    }

    @Test void aCrashInAnAnswerIsLogged() {
        watch();
        viewer().ask(Ask.of("Test", Shade.RED, Arg.whole("amount", 1, 5)).then((v, n) -> { throw new IllegalStateException("oops"); }));
        answers.getLast().accept("3");
        assertEquals("Something went wrong. Please tell the server staff.", PlainTextComponentSerializer.plainText().serialize(player.nextComponentMessage()));
        assertThrows(IllegalStateException.class, () -> viewer().ask(Ask.of("Test", Shade.RED, Arg.text("name"))), "no then(...)");
    }
}
