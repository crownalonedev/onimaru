package onimaru;

import onimaru.command.*;
import onimaru.hud.*;
import onimaru.menu.*;
import onimaru.message.*;
import onimaru.sound.*;
import onimaru.text.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CommandTest {
    /** Someone who writes down what they're told. */
    static class Person implements Viewer, Caller {
        @Override public void ask(onimaru.menu.Ask<?> ask) { }
        @Override public List<onimaru.menu.Thing> things() { return List.of(); }
        @Override public List<onimaru.menu.Thing> take() { return List.of(); }
        @Override public void give(List<onimaru.menu.Thing> things) { }
        @Override public boolean exists(onimaru.menu.Icon icon) { return true; }
        @Override public boolean fits(List<onimaru.menu.Thing> things) { return true; }
        final UUID id = UUID.randomUUID();
        final String name;
        final boolean console;
        final List<Text> told = new ArrayList<>();
        final Set<String> may = new HashSet<>();
        List<Viewer> online = List.of();
        Person(String name, boolean console) { this.name = name; this.console = console; }
        String last() { return told.getLast().plain(); }
        @Override public Receiver receiver() { return this; }
        @Override public Viewer viewer() { return console ? null : this; }
        @Override public boolean may(String permission) { return may.contains(permission); }
        @Override public List<Viewer> players() { return online; }
        @Override public UUID id() { return id; }
        @Override public String name() { return name; }
        @Override public void tell(Text message) { told.add(message); }
        @Override public void tell(Text message, List<Text> under) { told.add(message); told.addAll(under); }
        @Override public void open(Screen screen) { }
        @Override public void refresh() { }
        @Override public void turnTo(int page) { }
        @Override public void close() { }
        @Override public <T> T as(Class<T> type) { return null; }
        @Override public void title(Title title) { }
        @Override public void actionBar(Text line) { }
        @Override public void actionBar(Text line, Duration time) { }
        @Override public void announce(Announcement news) { }
        @Override public void sidebar(Function<Viewer, Sidebar> view) { }
        @Override public void clearSidebar() { }
        @Override public void bar(String id, Function<Viewer, Bar> view) { }
        @Override public void hideBar(String id) { }
        @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) { return null; }
        @Override public void redraw() { }
        @Override public void play(Cue cue) { }
        @Override public void play(Sound sound) { }
    }

    final Person steve = new Person("Steve", false), alex = new Person("Alex", false), console = new Person("Console", true);
    final List<String> ran = new ArrayList<>();
    final Arg<Viewer> who = Arg.otherPlayer("player");
    final Arg<Integer> amount = Arg.whole("amount", 1, 1_000);
    final Arg<String> why = Arg.text("message");
    final Command pay = Command.of("pay", "Send someone coins.").aliases("p").with(who, amount).maybe(why)
        .runs(c -> ran.add(c.get(who).name() + " " + c.get(amount) + " " + c.find(why).orElse("-")));
    final Command coins = Command.of("coins", "Everything about coins.").console()
        .sub(Command.of("top", "Who has the most.").runs(c -> ran.add("top")))
        .sub(Command.of("give", "Make coins.").permission("coins.give").console().with(amount).runs(c -> ran.add("give " + c.get(amount))));
    { steve.online = List.of(alex, steve); }

    String fails(Command command, String line) { command.run(steve, line); assertEquals(List.of(), ran); return steve.last(); }
    static List<String> words(List<Suggestion> s) { return s.stream().map(Suggestion::word).toList(); }
    static String fix(Text text) { return text.parts().stream().filter(p -> p.touch() != null).map(p -> ((Touch.Suggest) p.touch().click()).words()).findFirst().orElse(null); }

    @Test void goodInputRuns() {
        pay.run(steve, "pay alex 50");
        pay.run(steve, "p  Alex  1k   thanks  a lot ");
        assertEquals(List.of("Alex 50 -", "Alex 1000 thanks  a lot"), ran);
        assertEquals(List.of(), steve.told);
    }

    @Test void whatsMissingIsNamed() {
        assertEquals("Add the player: /pay <player> <amount> [message]", fails(pay, "pay"));
        assertEquals("Add the amount: /pay Alex <amount> [message]", fails(pay, "pay Alex"));
        assertEquals("/pay Alex ", fix(steve.told.getLast()));
    }

    @Test void aTypoGetsAFix() {
        assertEquals("\"Alxe\" isn't online. Did you mean Alex?", fails(pay, "p Alxe 50 for you"));
        assertEquals("/pay Alex 50 for you", fix(steve.told.getLast()));
        assertEquals("\"Herobrine\" isn't online.", fails(pay, "pay Herobrine 5"));
        assertEquals("You can't pick yourself.", fails(pay, "pay steve 5"));
    }

    @Test void numbersAreExplained() {
        assertEquals("\"lots\" isn't a number.", fails(pay, "pay Alex lots"));
        assertEquals("The amount must be 1 or more.", fails(pay, "pay Alex -5"));
        assertEquals("The amount can be 1,000 at most.", fails(pay, "pay Alex 2k"));
        assertEquals("The amount can be 1,000 at most.", fails(pay, "pay Alex 999999999999999b"));
        assertEquals("The amount must be a whole number.", fails(pay, "pay Alex 1.5"));
        for (var bad : List.of("NaN", "1e9", "0x10", ".", "-", "1,00", "k", "١")) assertTrue(fails(pay, "pay Alex " + bad).endsWith("isn't a number."), bad);
        pay.run(steve, "pay Alex .5k");
        assertEquals(List.of("Alex 500 -"), ran);
    }

    @Test void moneyAndTime() {
        var price = Arg.money("price", .01, 1e9);
        var time = Arg.time("time", Duration.ofDays(30));
        var sell = Command.of("sell", "Sell something.").with(price, time).runs(c -> ran.add(c.get(price) + " " + c.get(time)));
        assertEquals("\"5\" isn't a time. Write it like 10m, 2h or 1d.", fails(sell, "sell 5 5"));
        assertEquals("The time can be 30d at most.", fails(sell, "sell 5 5w"));
        assertEquals("The time must be longer than that.", fails(sell, "sell 5 0s"));
        assertEquals("The price must be 0.01 or more.", fails(sell, "sell 0.001 1h"));
        sell.run(steve, "sell $2.5k 1h30m");
        assertEquals(List.of("2500.0 PT1H30M"), ran);
    }

    @Test void choicesListWhatThereIs() {
        var kit = Arg.choice("kit", List.of("Miner", "Archer", "Old Knight"), k -> k);
        var command = Command.of("kit", "Take a kit.").with(kit).runs(c -> ran.add(c.get(kit)));
        assertEquals("There's no \"mienr\". Did you mean miner?", fails(command, "kit mienr"));
        assertEquals("There's no \"wizard\". Pick miner, archer or old_knight.", fails(command, "kit wizard"));
        assertEquals("That's too many words. Use /kit <kit>.", fails(command, "kit miner now"));
        assertEquals(List.of("old_knight"), words(command.suggest(steve, "kit kni")));
        assertEquals(List.of(), words(command.suggest(steve, "kit ner")));
        command.run(steve, "kit old_knight");
        assertEquals(List.of("Old Knight"), ran);
        var none = Command.of("home", "Go home.").with(Arg.choice("home", c -> List.<String>of(), h -> h)).runs(c -> { });
        none.run(steve, "home base");
        assertEquals("There's no home to pick yet.", steve.last());
        Command.of("home", "Go home.").with(Arg.choice("home", c -> List.<String>of(), h -> h).ifNone("You have no homes. Use /sethome first.")).runs(c -> { }).run(steve, "home base");
        assertEquals("You have no homes. Use /sethome first.", steve.last());
    }

    @Test void aListCanDependOnWhatCameBefore() {
        var homes = Map.of("Alex", List.of("farm", "hut"), "Steve", List.of("base"));
        var owner = Arg.player("player");
        var home = Arg.choice("home", c -> homes.get(c.get(owner).name()), h -> h);
        var remove = Command.of("removehome", "Remove a home.").with(owner, home).runs(c -> ran.add(c.get(owner).name() + " " + c.get(home)));
        assertEquals(List.of("farm", "hut"), words(remove.suggest(steve, "removehome Alex ")));
        assertEquals(List.of("base"), words(remove.suggest(steve, "removehome Steve ")));
        assertEquals(List.of(), words(remove.suggest(steve, "removehome Nobody ")));
        assertEquals("There's no \"base\". Pick farm or hut.", fails(remove, "removehome Alex base"));
        remove.run(steve, "removehome alex HUT");
        assertEquals(List.of("Alex hut"), ran);
    }

    @Test void longHelpKeepsItsDescription() {
        var long1 = Command.of("homes", "Everything about homes.").sub(Command.of("administration", "Remove a home of any player for good.").with(who, amount).runs(c -> { }));
        long1.run(steve, "homes");
        assertEquals("  Remove a home of any player for good.", steve.last());
    }

    @Test void suggestionsFollowWhatsTyped() {
        assertEquals(List.of("Alex"), words(pay.suggest(steve, "pay ")));
        assertEquals(List.of("1", "10", "100", "1000"), words(pay.suggest(steve, "pay Alex ")));
        assertEquals(List.of("1", "10", "100", "1000"), words(pay.suggest(steve, "pay Alex 1")));
        assertEquals(List.of(), words(pay.suggest(steve, "pay Alex 10 he")));
        assertEquals(List.of("top"), words(coins.suggest(steve, "coins ")));
        steve.may.add("coins.give");
        assertEquals(List.of("top", "give"), words(coins.suggest(steve, "coins ")));
        assertEquals(List.of("give"), words(coins.suggest(steve, "coins g")));
        assertEquals(4, coins.suggest(steve, "coins give ").size());
        assertEquals(List.of(), pay.suggest(console, "pay "));
    }

    @Test void subcommands() {
        assertEquals("There's no /coins tpo. Did you mean top?", fails(coins, "coins tpo"));
        assertEquals("/coins top", fix(steve.told.getLast()));
        assertEquals("You don't have permission to use /coins give.", fails(coins, "coins give 5"));
        steve.told.clear();
        coins.run(steve, "coins");
        assertEquals(List.of("Everything about coins.", "/coins top  Who has the most."), steve.told.stream().map(Text::plain).toList());
        coins.run(steve, "coins TOP");
        assertEquals(List.of("top"), ran);
    }

    @Test void theConsole() {
        pay.run(console, "pay Alex 5");
        assertEquals("Only players can use /pay.", console.last());
        coins.run(console, "coins top");
        assertEquals("Only players can use /coins top.", console.last());
        console.may.add("coins.give");
        coins.run(console, "coins give 5");
        assertEquals(List.of("give 5"), ran);
    }

    @Test void longNonsenseIsCutOff() { assertTrue(fails(pay, "pay " + "x".repeat(200) + " 5").length() < 60); }

    /** A changed game can send far more than anyone types. */
    @Test void hugeInputIsRefusedQuickly() {
        var time = Command.of("wait", "Wait.").with(Arg.time("time", Duration.ofDays(1))).runs(c -> { });
        var kit = Command.of("kit", "Take a kit.").with(Arg.choice("kit", IntStream.range(0, 2_000).mapToObj(i -> "Knight Number " + i).toList(), k -> k)).runs(c -> { });
        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            assertTrue(fails(time, "wait " + "1s".repeat(16_000)).endsWith("Write it like 10m, 2h or 1d."));
            for (int i = 0; i < 20; i++) fails(kit, "kit " + "x".repeat(32_000));
            for (int i = 0; i < 20; i++) kit.suggest(steve, "kit " + "x".repeat(32_000));
        });
    }

    @Test void mistakesInTheCodeAreCaughtEarly() {
        assertThrows(IllegalArgumentException.class, () -> Command.of("/pay", ""));
        assertThrows(IllegalArgumentException.class, () -> Command.of("say", "").with(why, amount));
        assertThrows(IllegalArgumentException.class, () -> Command.of("say", "").with(amount, amount));
        assertThrows(IllegalArgumentException.class, () -> Command.of("say", "").maybe(amount).with(why));
        assertThrows(IllegalStateException.class, () -> Command.of("say", "").run(steve, "say"));
        var forgot = Command.of("say", "").maybe(amount).runs(c -> c.get(amount));
        assertThrows(IllegalStateException.class, () -> forgot.run(steve, "say"));
    }
}
