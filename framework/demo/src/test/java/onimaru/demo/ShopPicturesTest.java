package onimaru.demo;

import onimaru.check.StyleCheck;
import onimaru.menu.*;
import onimaru.render.*;
import onimaru.text.Theme;
import org.junit.jupiter.api.*;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Draws the three approved menus with the real framework code, into demo/build/pictures. */
class ShopPicturesTest {
    static GameFiles files;
    static MenuPainter painter;
    static final Path PAINTED = Path.of("build/painted-skins");
    static final TextureMenus NONE = new TextureMenus(List::of);
    final ShopMenus menus = new ShopMenus(new Shop(new Pocket(1_000)), NONE);

    @BeforeAll static void open() throws Exception { files = GameFiles.installed("1.21.11").skins(paintedSkins()); painter = new MenuPainter(files, Theme.standard()); }
    @AfterAll static void close() throws Exception { files.close(); assertFalse(java.nio.file.Files.exists(Path.of("build/skins")), "tests never download skins"); }

    /** Made-up skins under the ids the demo uses, so the tests need no internet. */
    static Path paintedSkins() throws Exception {
        var folder = java.nio.file.Files.createDirectories(PAINTED);
        int color = 0;
        for (var head : HeadMenus.HEADS) {
            var skin = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int main = java.awt.Color.HSBtoRGB(color++ / (float) HeadMenus.HEADS.size(), .7f, .9f);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 32; x++) skin.setRGB(x, y, (y == 11 && (x == 10 || x == 13)) ? 0xFF000000 : main);
            javax.imageio.ImageIO.write(skin, "png", folder.resolve(head.icon().name() + ".png").toFile());
        }
        return folder;
    }

    static Shop.Section ores() { return Shop.SECTIONS.stream().filter(s -> s.category().name().equals("Ores & Minerals")).findFirst().orElseThrow(); }
    static Shop.Item diamond() { return ores().items().stream().filter(i -> i.id().equals("diamond")).findFirst().orElseThrow(); }

    void draw(Screen screen, int pointedAt, String name, String... expectedNotes) {
        var look = screen.draw(new onimaru.test.PretendPlayer("Steve").allow("onimarudemo.heads")).look(0);
        assertEquals(List.of(), StyleCheck.check(look, Theme.standard()));
        var picture = painter.paint(look, pointedAt, 3);
        picture.save(Path.of("build/pictures", name + ".png"));
        assertEquals(List.of(), picture.mistakes());
        assertEquals(List.of(expectedNotes), picture.notes());
    }

    @Test void shop() { draw(menus.main(), 25, "shop", "The enchanted shine moves in the game; the picture shows it standing still"); }
    @Test void ore() { draw(menus.list(ores()), 16, "ores"); }
    @Test void purchase() { draw(menus.buy(ores(), diamond(), 16), 41, "buy"); }
    @Test void tooExpensive() { draw(menus.buy(ores(), ores().items().stream().max(Comparator.comparingDouble(Shop.Item::buy)).orElseThrow(), 64), 41, "too-expensive"); }

    @Test void everyScreenFollowsTheStyle() {
        for (var section : Shop.SECTIONS) {
            assertEquals(List.of(), StyleCheck.check(menus.list(section).draw(null).look(0), Theme.standard()), section.category().name());
            for (var item : section.items()) assertEquals(List.of(), StyleCheck.check(menus.buy(section, item, 1).draw(null).look(0), Theme.standard()), item.name());
        }
    }

    /** Things kept in memory, starting with 23 diamonds. */
    static final class Pocket implements Shop.Bag {
        final Map<Shop.Item, Integer> things = new HashMap<>(Map.of(diamond(), 23));
        final int most;
        Pocket(int most) { this.most = most; }
        @Override public int count(Shop.Item item) { return things.getOrDefault(item, 0); }
        @Override public int room(Shop.Item item) { return most - count(item); }
        @Override public void add(Shop.Item item, int amount) { things.merge(item, amount, Integer::sum); }
        @Override public void take(Shop.Item item, int amount) { things.merge(item, -amount, Integer::sum); }
    }

    @Test void aFullInventoryCostsNothing() {
        var shop = new Shop(new Pocket(30));
        assertFalse(shop.buy(diamond(), 16));
        assertEquals(12_450, shop.balance());
        draw(new ShopMenus(shop, NONE).buy(ores(), diamond(), 16), 41, "full");
    }

    @Test void customItemsShowUpOnceThereAreSome() {
        var icons = new ArrayList<Icon>();
        var shop = new ShopMenus(new Shop(new Pocket(1_000)), new TextureMenus(() -> icons));
        var player = new onimaru.test.PretendPlayer("Steve").allow("onimarudemo.items");
        player.open(shop.main());
        assertFalse(player.read().contains("Custom Items"));
        icons.addAll(List.of(Icon.of("nexo:forest_axe"), Icon.of("itemsadder:gems:ruby")));
        player.open(shop.main());
        player.click("Custom Items").click("Ruby");
        assertEquals(List.of("itemsadder:gems:ruby"), player.given().stream().map(t -> t.icon().id()).toList());
        assertEquals("You got Ruby.", player.messages().getLast());
        assertThrows(AssertionError.class, () -> { var other = new onimaru.test.PretendPlayer("Kim"); other.open(shop.main()); other.click("Custom Items"); });
    }

    @Test void playerHeads() {
        var player = new onimaru.test.PretendPlayer("Steve");
        player.open(menus.main());
        assertFalse(player.buttons().contains("Player Heads"), "free items are only for the staff");
        player.allow("onimarudemo.heads").open(menus.main());
        player.click("Player Heads");
        assertEquals("Player Heads", player.title());
        assertTrue(player.look().slots().values().stream().anyMatch(s -> s.icon().id().equals("player:" + player.id())));
        var picture = painter.paint(player.look(), null, 3);
        picture.save(Path.of("build/pictures/heads.png"));
        assertEquals(List.of(), picture.mistakes());
        assertEquals(List.of(), StyleCheck.check(player.look(), Theme.standard()));
        player.click("Present");
        assertEquals(HeadMenus.HEADS.getFirst().icon().id(), player.given().getLast().icon().id());
        assertEquals("Present", player.given().getLast().name());
        assertEquals("You got Present.", player.messages().getLast());
        player.click("Your Head");
        assertEquals("player:" + player.id(), player.given().getLast().icon().id());
        assertEquals("You got your head.", player.messages().getLast());
        var typing = new onimaru.test.PretendPlayer("Kim").allow("onimarudemo.heads");
        typing.type(new DemoCommands(v -> new Shop(new Pocket(1)), NONE, (time, run) -> { }).all(null, null, null, null).stream().filter(c -> c.name().equals("heads")).findFirst().orElseThrow(), "/heads");
        assertEquals("Player Heads", typing.title());
    }

    @Test void sellingYourOwnItems() {
        try (var studio = onimaru.test.Studio.minecraft("1.21.11").skins(PAINTED)) {
            var shop = new Shop(new Pocket(1_000));
            var player = new onimaru.test.PretendPlayer("Steve");
            player.open(new ShopMenus(shop, NONE).main());
            studio.shoot("shop-sell", player, "Sell Items");
            player.click("Sell Items");
            for (var name : List.of("Ores & Minerals", "Blocks")) { player.open(new ShopMenus(shop, NONE).main()); player.click(name).click("Sell Items"); assertEquals("Sell Items", player.title()); }
            var typing = new onimaru.test.PretendPlayer("Kim");
            typing.type(new DemoCommands(v -> shop, NONE, (time, run) -> { }).all(null, null, null, null).stream().filter(c -> c.name().equals("sell")).findFirst().orElseThrow(), "/sell");
            assertEquals("Sell Items", typing.title());
            studio.shoot("sell-empty", player, "Nothing to Sell");
            var worn = new onimaru.test.PretendPlayer("Alex");
            worn.open(v -> Menu.put("Repair", onimaru.text.Shade.CYAN).slots(3).cancel("Back.", Click::close).blocked("No", d -> { }).build());
            for (double wear : new double[]{.1, .5, .9}) worn.put(Thing.of("diamond_sword", 1).worn(wear));
            studio.shoot("worn", worn);
            player.put(Thing.of("diamond", 96)).put(Thing.of("gold_ingot", 12)).put(Thing.of("stick", 3)).put(Thing.of("diamond_sword", 1).named("Moonlight"));
            assertEquals(List.of("The shop doesn't buy that.", "Named, enchanted and damaged items can't be sold."), player.actionBars());
            assertEquals(2, player.given().size());
            studio.shoot("sell", player, "Sell Everything");
            player.click("Sell Everything");
            assertEquals(12_450 + 96 * 40 + 120, shop.balance());
            assertEquals(List.of(), player.things());
            assertTrue(player.buttons().contains("Nothing to Sell"));
            player.put(Thing.of("diamond", 5)).click("Cancel");
            assertEquals(5, player.given().getLast().amount());
            assertEquals("Server Shop", player.title());
        } catch (java.io.IOException problem) { throw new java.io.UncheckedIOException(problem); }
    }

    @Test void itemsWaitWhileSomeoneTypes() {
        var player = new onimaru.test.PretendPlayer("Steve");
        var got = new ArrayList<String>();
        Screen auction = v -> Menu.put("Auction", onimaru.text.Shade.RED).slots(1).cancel("Back.", Click::close).confirm("Set Price", d -> { }, "to set a price",
            c -> c.ask(Ask.of("Auction", onimaru.text.Shade.RED, onimaru.command.Arg.money("price", 1, 100)).then((w, price) -> got.add(w.take().getFirst().name() + price)))).build();
        player.open(auction);
        player.put(Thing.of("diamond", 1)).click("Set Price").cancelAsk();
        assertEquals(1, player.things().size());
        player.click("Set Price").answer("free").answer("50");
        assertEquals(List.of("Diamond50.0"), got);
        assertEquals(List.of(), player.things());
        assertEquals(List.of(), player.given());
        player.put(Thing.of("diamond", 1)).click("Set Price").leave();
        assertEquals(1, player.given().size());
        player.open(v -> Menu.put("Wrong", onimaru.text.Shade.RED).cancel("Back.", Click::close).confirm("Go", d -> { }, "to go", c -> { c.take(); c.ask(Ask.of("Name", onimaru.text.Shade.RED, onimaru.command.Arg.text("name")).then((w, n) -> { })); }).build());
        player.put(Thing.of("diamond", 1));
        assertThrows(AssertionError.class, () -> player.click("Go"));
    }

    @Test void typingAnAmount() {
        try (var studio = onimaru.test.Studio.minecraft("1.21.11").skins(PAINTED)) {
            var player = new onimaru.test.PretendPlayer("Steve");
            player.open(menus.buy(ores(), diamond(), 16));
            player.click("Type an Amount");
            assertFalse(player.isOpen());
            assertEquals("16", player.box().start());
            studio.shootAsk("ask", player);
            player.answer("lots");
            assertEquals("lots", player.box().start());
            studio.shootAsk("ask-wrong", player);
            System.out.println(player.mistake());
            player.answer("9999");
            System.out.println(player.mistake());
            player.answer("100");
            assertFalse(player.isAsked());
            assertTrue(player.details("Diamond").contains("▪ Amount: 100") || player.details("Diamond").toString().contains("100"), player.read());
            player.click("Type an Amount").cancelAsk();
            assertTrue(player.details("Diamond").toString().contains("100"));
            studio.shoot("buy-100", player, "Type an Amount");
        } catch (java.io.IOException problem) { throw new java.io.UncheckedIOException(problem); }
    }

    @Test void soundMenus() {
        var using = new onimaru.sound.SoundSet[]{onimaru.sound.SoundSet.soft()};
        var sounds = new SoundMenus(() -> using[0], s -> using[0] = s);
        var player = new onimaru.test.PretendPlayer("Steve");
        player.open(sounds.main());
        draw(sounds.main(), 22, "sounds", "The enchanted shine moves in the game; the picture shows it standing still");
        player.click("Samurai").click("Success");
        painter.paint(player.look(), 10, 3).save(Path.of("build/pictures/sounds-samurai.png"));
        assertEquals(List.of(), StyleCheck.check(player.look(), Theme.standard()));
        player.click("Use This Style");
        assertSame(onimaru.sound.SoundSet.samurai(), using[0]);
        assertTrue(player.buttons().contains("In Use"));
        assertEquals(List.of(onimaru.sound.Cue.CLICK, onimaru.sound.Cue.SUCCESS), player.sounds());
    }

    @Test void messageMenu() {
        try (var studio = onimaru.test.Studio.minecraft("1.21.11").skins(PAINTED)) {
            var player = new onimaru.test.PretendPlayer("Steve").tag("Demo", onimaru.text.Shade.ORANGE);
            var menus = new MessageMenus(player);
            player.open(menus.main());
            studio.shoot("messages", player, "Chat Buttons");
            for (var name : List.of("Success", "Not Possible", "Links", "Announcement", "Chat Buttons")) { player.open(menus.main()); player.click(name); }
            assertFalse(player.isOpen());
            studio.shootScreen("chat", player);
            studio.shootScreen("chat-button", player, "Accept");
            player.clickChat("Accept");
            assertEquals("You accepted the duel.", player.messages().getLast());
            assertThrows(AssertionError.class, () -> player.clickChat("Accept"));
            var other = new onimaru.test.PretendPlayer("Alex");
            other.open(menus.main());
            other.click("Title");
            other.open(menus.main());
            other.click("Action Bar");
            assertEquals(List.of("Level Up / You reached level 5"), other.titles());
            studio.shootScreen("title", other);
        } catch (java.io.IOException problem) { throw new java.io.UncheckedIOException(problem); }
    }

    @Test void commands() {
        var shop = new Shop(new Pocket(10_000));
        var later = new ArrayList<Runnable>();
        var commands = new DemoCommands(v -> shop, NONE, (time, run) -> later.add(run));
        var alex = new onimaru.test.PretendPlayer("Alex");
        var player = new onimaru.test.PretendPlayer("Steve").tag("Demo", onimaru.text.Shade.ORANGE).online(alex).allow("onimarudemo.give");
        try (var studio = onimaru.test.Studio.minecraft("1.21.11").skins(PAINTED)) {
            assertEquals(List.of("block_of_diamond"), player.suggestions(commands.buy(), "/buy block_of_dia"));
            assertEquals(List.of("diamond", "block_of_diamond"), player.suggestions(commands.buy(), "/buy dia").stream().filter(w -> !w.startsWith("diamond_")).toList());
            studio.shootTyping("typing-buy", player, commands.buy(), "/buy dia");
            player.type(commands.buy(), "/buy diamond 16").type(commands.buy(), "/buy dimaond 16").type(commands.buy(), "/buy rocket_launcher 5").type(commands.coins(), "/coins give Alxe 50")
                .type(commands.coins(), "/coins give Alex lots").type(commands.remind(), "/remind 10m").type(commands.remind(), "/remind 10m feed the dog").type(commands.coins(), "/coins");
            assertEquals("Everything about your money.\n/coins show  See how much you have.\n/coins top  See who has the most.\n/coins give <player> <amount>  Give someone money.", player.messages().getLast());
            studio.shootTyping("typing-coins", player, commands.coins(), "/coins give Al");
            studio.shootScreen("command-fix", player, "Alex");
            later.getFirst().run();
            assertEquals("Reminder: feed the dog", player.messages().getLast());
        } catch (java.io.IOException problem) { throw new java.io.UncheckedIOException(problem); }
    }

    @Test void sidebarAndBars() {
        var shop = new Shop(new Pocket(10_000));
        var screens = new ScreenMenus(v -> shop, () -> 3);
        var player = new onimaru.test.PretendPlayer("Steve").tag("Demo", onimaru.text.Shade.ORANGE);
        onimaru.test.PretendPlayer.everyone(player).sidebar(screens::sidebar);
        onimaru.test.PretendPlayer.everyone(player).bar("boss", screens::boss);
        try (var studio = onimaru.test.Studio.minecraft("1.21.11").skins(PAINTED)) {
            player.open(screens.main());
            studio.shoot("screen-menu", player, "Sidebar");
            for (int i = 0; i < 3; i++) player.click("Boss");
            player.click("Countdown").pass(java.time.Duration.ofSeconds(4));
            assertEquals(List.of("Shogun  125 of 200 health", "The race starts in 6s"), player.bars());
            studio.shootScreen("sidebar", player);
            player.pass(java.time.Duration.ofSeconds(6));
            assertEquals(List.of("Go"), player.titles());
            studio.shootScreen("race-start", player);
            player.open(screens.main());
            for (int i = 0; i < 5; i++) player.click("Boss");
            assertEquals(List.of(), player.bars());
            player.click("Sidebar");
            assertEquals(List.of(), player.sidebar());
            player.click("Sidebar");
            assertFalse(player.sidebar().isEmpty());
        } catch (java.io.IOException problem) { throw new java.io.UncheckedIOException(problem); }
    }

    @Test void buyingAndSellingAddUp() {
        var shop = new Shop(new Pocket(1_000));
        assertTrue(shop.buy(diamond(), 16));
        assertEquals(10_530, shop.balance());
        assertEquals(39, shop.owned(diamond()));
        assertEquals(39, shop.sell(diamond(), 64));
        assertEquals(0, shop.sell(diamond(), 1));
        assertFalse(shop.buy(diamond(), 0));
    }

    @Test void animations() {
        var played = new ArrayList<String>();
        var menus = new AnimationMenus((viewer, name, everyone, speed) -> played.add(name + " " + everyone + " " + speed));
        draw(menus.main(), 21, "animations", "The enchanted shine moves in the game; the picture shows it standing still");
        var player = new onimaru.test.PretendPlayer("Steve");
        player.open(menus.main());
        for (var name : List.of("Slice", "Speed", "Who Sees It", "Crate")) { if (!player.isOpen()) player.open(menus.main()); player.click(name); }
        assertEquals(List.of("slice false 1.0", "crate true 0.25"), played);
    }

    /** Every example is right by the numbers, with no jumps, no late sounds and nothing in the floor. */
    @Test void animationsHaveNothingToFix() throws Exception {
        try (var film = onimaru.film.Film.of(Path.of("src/main/resources/animations"))) {
            assertEquals(List.of("crate", "crate_in", "crate_prize", "crate_spin", "level_up", "slice", "sunset_cut"), film.names());
            for (var name : film.names()) assertEquals(List.of(), film.review(name).fix(), name);
        }
    }
}
