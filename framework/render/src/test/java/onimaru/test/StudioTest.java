package onimaru.test;

import onimaru.menu.*;
import onimaru.message.*;
import onimaru.sound.Cue;
import onimaru.text.*;
import org.junit.jupiter.api.*;

import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class StudioTest {
    final PretendPlayer player = new PretendPlayer("Steve");

    static Button button(String name) { return Button.of("stone").name(name, Shade.AQUA).onClick("to try", c -> c.viewer().tell(Text.of(Job.LABEL, "Tried " + name))); }

    @Test void clicksByName() {
        player.open(v -> Menu.main("Test").item(button("One")).item(button("Two")).build());
        player.click("Two");
        assertEquals(List.of("Tried Two"), player.messages());
        assertEquals(List.of("One", "Two", "Close"), player.buttons());
        assertTrue(player.read().contains("Click to try!"));
        player.click("Close");
        assertFalse(player.isOpen());
    }

    @Test void saysWhatIsThereWhenAButtonIsMissing() {
        player.open(v -> Menu.main("Test").item(button("One")).build());
        assertEquals("No button called \"Three\" in \"Test\". There are: One, Close", assertThrows(AssertionError.class, () -> player.click("Three")).getMessage());
    }

    @Test void buttonsThatDoNothingAreReported() {
        player.open(v -> Menu.main("Test").item(Button.of("stone").name("Info", Shade.AQUA)).build());
        assertThrows(AssertionError.class, () -> player.click("Info"));
    }

    @Test void everyKindOfClickHasItsSound() {
        player.open(v -> Menu.main("Test").items(IntStream.range(0, 30).boxed().toList(), i -> i == 0 ? button("Quiet") : i == 1 ? Button.of("stone").name("Buy", Shade.AQUA).onClick("to buy", c -> c.success(Text.of(Job.LABEL, "Bought"))) : button("Thing " + i)).build());
        player.click("Quiet").click("Buy").click("Next page").click("Close");
        assertEquals(List.of(Cue.CLICK, Cue.SUCCESS, Cue.PAGE, Cue.CLOSE), player.sounds());
    }

    @Test void readsWhatAPlayerIsTold() {
        player.tell(Text.of(Job.LABEL, "Hello"));
        player.announce(Announcement.of("Event", Shade.PINK).line("It starts now."));
        player.title(Title.of("Level Up", Shade.GREEN).under("You reached level 5").sound(Cue.SUCCESS));
        player.actionBar(Text.of(Job.VALUE, "5 seconds"));
        assertEquals(List.of("Hello", "Event\nIt starts now."), player.messages());
        assertEquals(List.of("Level Up / You reached level 5"), player.titles());
        assertEquals(List.of("5 seconds"), player.actionBars());
        assertEquals(List.of(Cue.ANNOUNCE, Cue.SUCCESS), player.sounds());
    }

    @Test void chatButtonsWorkOnceEach() {
        for (int i = 0; i < 2; i++) player.tell(Text.of(Job.LABEL, "Duel? ").plus(Text.button("Accept", Job.CONFIRM, "to accept", v -> v.success(Text.of(Job.LABEL, "Accepted")))));
        player.clickChat("Accept");
        assertEquals("Accepted", player.messages().getLast());
        assertThrows(AssertionError.class, () -> player.clickChat("Accept"));
        assertThrows(AssertionError.class, () -> player.clickChat("Deny"));
    }

    @Test void tooLongATitleIsCaught() throws Exception {
        try (var studio = Studio.minecraft("1.21.11")) {
            player.title(Title.of("You have reached level five", Shade.GREEN));
            assertTrue(assertThrows(AssertionError.class, () -> studio.shootScreen("long-title", player)).getMessage().contains("too long for a title"));
        }
    }

    @Test void aGroupHearsTheSame() {
        var alex = new PretendPlayer("Alex");
        PretendPlayer.all(player, alex).ask(Text.of(Job.LABEL, "Ready?"));
        for (var p : List.of(player, alex)) { assertEquals(List.of("Ready?"), p.messages()); assertEquals(List.of(Cue.ASK), p.sounds()); }
    }

    @Test void titlesAndActionBarsEnd() {
        player.actionBar(Text.of(Job.VALUE, "1"), java.time.Duration.ofSeconds(1));
        player.title(Title.of("Fight", Shade.RED));
        player.pass(java.time.Duration.ofSeconds(1));
        assertNull(player.hud(false).actionBar());
        assertNotNull(player.hud(false).title());
        assertNull(player.pass(java.time.Duration.ofSeconds(2)).hud(false).title());
        assertEquals(List.of("1"), player.actionBars());
        player.tell(Text.of(Job.LABEL, "Old"));
        player.pass(java.time.Duration.ofSeconds(8)).tell(Text.of(Job.LABEL, "New"));
        player.pass(java.time.Duration.ofSeconds(2));
        assertEquals(1, player.hud(false).chat().size());
        assertEquals(2, player.hud(true).chat().size());
    }

    @Test void theConsoleTypesToo() {
        var who = onimaru.command.Arg.player("player");
        var kick = onimaru.command.Command.of("kick", "Send someone away.").permission("kick").console().with(who).runs(c -> c.success(Text.of(Job.LABEL, "Bye, " + c.get(who).name() + ". ").plus(Job.VALUE, c.fromConsole() ? "Console" : "Player")));
        assertEquals(List.of("Bye, Steve. Console"), new PretendConsole().online(player).type(kick, "/kick steve").messages());
        assertThrows(AssertionError.class, () -> player.type(kick, "/kick Steve"));
        assertEquals(List.of("Bye, Steve. Player"), player.allow("kick").type(kick, "/kick Steve").messages());
    }

    @Test void turnsPages() {
        player.open(v -> Menu.main("Test").items(IntStream.range(0, 30).boxed().toList(), i -> button("Thing " + i)).build());
        player.click("Next page").click("Thing 29");
        assertEquals(List.of("Thing 28", "Thing 29", "Previous page", "Close"), player.buttons());
        assertEquals(List.of("Page 1 of 2", " ", "Click to turn back!"), player.details("Previous page"));
    }

    @Test void asksForTheServerPlayer() {
        assertTrue(assertThrows(AssertionError.class, () -> player.as(Integer.class)).getMessage().contains(".with(Integer.class"));
        assertEquals(4, player.with(Integer.class, 4).as(Integer.class));
    }

    @Test void picturesFailOnMistakes() throws Exception {
        try (var studio = Studio.minecraft("1.21.11")) {
            player.open(v -> Menu.main("Test").item(button("One")).build());
            assertTrue(studio.shoot("fine", player, "One").mistakes().isEmpty());
            player.open(v -> Menu.main("Test").item(Button.of("dimond").name("Oops", Shade.AQUA).details(d -> d.about("x".repeat(60)))).build());
            var problem = assertThrows(AssertionError.class, () -> studio.shoot("wrong", player)).getMessage();
            assertTrue(problem.contains("no item called dimond") && problem.contains("too long for one line"), problem);
        }
    }

    @Test void testsCanAskForAButtonsIcon() {
        var player = new PretendPlayer("Steve");
        player.open(v -> onimaru.menu.Menu.main("Kits").item(onimaru.menu.Button.of(onimaru.menu.Icon.of("bread").shiny()).name("Food", onimaru.text.Shade.PINK)).build());
        assertEquals("minecraft:bread", player.icon("Food").id());
        assertTrue(player.icon("Food").glint());
    }

    @Test void aPlayerHearsWhyTheyCantGetSomething() {
        var player = new PretendPlayer("Steve").missing("nexo:ruby");
        var bread = onimaru.menu.Thing.of("bread", 1);
        var ruby = onimaru.menu.Thing.of("nexo:ruby", 1);
        assertNull(player.whyNot(bread));
        assertEquals("This server doesn't have Ruby. Please tell the server staff.", player.whyNot(bread, ruby));
        player.room(false);
        assertEquals("Make some room in your inventory first.", player.whyNot(bread));
        assertEquals("This server doesn't have Ruby. Please tell the server staff.", player.whyNot(bread, ruby), "making room wouldn't help");
    }
}
