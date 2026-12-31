package onimaru.test;

import onimaru.check.StyleCheck;
import onimaru.hud.*;
import onimaru.hud.Bar.Tint;
import onimaru.sound.Cue;
import onimaru.text.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ScreenTest {
    final PretendPlayer steve = new PretendPlayer("Steve"), alex = new PretendPlayer("Alex");

    static Sidebar box(String title) { return Sidebar.of(title, Shade.ORANGE).heading("You").value("Rank", "Samurai").money("Money", 12_450).foot("play.example.com"); }
    static String left(Duration d) { return onimaru.menu.Details.time(d); }

    @Test void reads() {
        assertEquals(List.of(), steve.sidebar());
        steve.sidebar(v -> box(v.name()));
        assertEquals(List.of("Steve", " ", "You", "• Rank: Samurai", "• Money: $12,450", " ", "play.example.com"), steve.sidebar());
        assertEquals("Rank: Samurai", Sidebar.of("A", Shade.RED).value("Rank", "Samurai").lines().getFirst().plain());
    }

    @Test void aTeamsSidebarReplacesTheUsualOne() {
        PretendPlayer.everyone(steve, alex).sidebar(v -> box("Lobby"));
        PretendPlayer.all(steve).sidebar(v -> box("Game"));
        assertEquals("Game", steve.sidebar().getFirst());
        assertEquals("Lobby", alex.sidebar().getFirst());
        steve.clearSidebar();
        assertEquals("Lobby", steve.sidebar().getFirst());
        steve.sidebar(v -> null);
        assertEquals(List.of(), steve.sidebar());
        PretendPlayer.everyone(steve, alex).clearSidebar();
        assertEquals(List.of(), alex.sidebar());
    }

    @Test void barsChangeAndHide() {
        var everyone = PretendPlayer.everyone(steve, alex);
        everyone.bar("event", Bar.of(Tint.PINK, "Double coins"));
        steve.bar("boss", Bar.of(Tint.RED, "Shogun").fill(50, 200));
        steve.bar("boss", Bar.of(Tint.RED, "Shogun").fill(25, 200));
        assertEquals(List.of("Double coins", "Shogun"), steve.bars());
        assertEquals(.125, steve.hud(false).bars().getLast().fill());
        steve.hideBar("event");
        everyone.bar("event", Bar.of(Tint.PINK, "Double coins now"));
        assertEquals(List.of("Shogun"), steve.bars());
        assertEquals(List.of("Double coins now"), alex.bars());
        everyone.hideBar("event");
        everyone.bar("event", Bar.of(Tint.PINK, "Again"));
        assertEquals(List.of("Shogun", "Again").size(), steve.bars().size());
    }

    @Test void countsDown() {
        var done = new ArrayList<String>();
        var both = PretendPlayer.all(steve, alex);
        var timer = both.countdown("start", Duration.ofSeconds(5), left -> Bar.of(Tint.GREEN, "Starts in " + left(left)), () -> done.add("go"));
        assertEquals(List.of("Starts in 5s"), steve.bars());
        steve.pass(Duration.ofMillis(1500));
        assertEquals(List.of("Starts in 4s"), alex.bars());
        assertEquals(.8, alex.hud(false).bars().getFirst().fill());
        alex.pass(Duration.ofSeconds(1));                                   // the same second, not another one
        assertEquals(Duration.ofSeconds(4), timer.left());
        steve.pass(Duration.ofSeconds(10));
        assertEquals(List.of("go"), done);
        assertEquals(List.of(), alex.bars());
        assertEquals(List.of(Cue.TICK, Cue.TICK, Cue.TICK), alex.sounds());
        assertFalse(timer.running());
    }

    @Test void stoppedAndReplacedCountdownsDontFinish() {
        var done = new ArrayList<String>();
        steve.countdown("a", Duration.ofSeconds(5), left -> Bar.of(Tint.GREEN, "One"), () -> done.add("one"));
        var two = steve.countdown("a", Duration.ofSeconds(5), left -> Bar.of(Tint.GREEN, "Two"), () -> done.add("two"));
        assertEquals(List.of("Two"), steve.bars());
        two.stop();
        assertEquals(List.of(), steve.bars());
        steve.pass(Duration.ofMinutes(1));
        assertEquals(List.of(), done);
    }

    @Test void oneCountdownCanStartTheNext() {
        steve.countdown("a", Duration.ofSeconds(2), left -> Bar.of(Tint.GREEN, "Get ready"), () -> steve.countdown("b", Duration.ofSeconds(9), left -> Bar.of(Tint.RED, "Fight"), () -> { }));
        steve.pass(Duration.ofSeconds(2));
        assertEquals(List.of("Fight"), steve.bars());
    }

    @Test void whatHappensAtTheEndStaysForSlowerClocks() {
        var both = PretendPlayer.all(steve, alex);
        both.countdown("a", Duration.ofSeconds(60), left -> Bar.of(Tint.GREEN, "Wait"), () -> { both.title(onimaru.message.Title.of("Go", Shade.GREEN)); both.tell(Text.of(Job.LABEL, "Run.")); });
        steve.pass(Duration.ofSeconds(60));
        alex.pass(Duration.ofSeconds(60));
        for (var p : List.of(steve, alex)) { assertNotNull(p.hud(false).title()); assertEquals(1, p.hud(false).chat().size()); }
        alex.pass(Duration.ofSeconds(4));
        assertNull(alex.hud(false).title());
        steve.pass(Duration.ofSeconds(10));
        assertEquals(0, steve.hud(false).chat().size());
    }

    @Test void aLongWaitGoesThroughSeveralCountdowns() {
        var done = new ArrayList<String>();
        steve.countdown("a", Duration.ofSeconds(5), left -> Bar.of(Tint.GREEN, "One"), () -> steve.countdown("b", Duration.ofSeconds(9), left -> Bar.of(Tint.RED, "Two " + left(left)), () -> done.add("b")));
        steve.pass(Duration.ofSeconds(8));
        assertEquals(List.of("Two 6s"), steve.bars());
        steve.pass(Duration.ofSeconds(6));
        assertEquals(List.of("b"), done);
    }

    @Test void aCountdownCanDifferForEachPlayer() {
        PretendPlayer.everyone(steve, alex).countdown("join", Duration.ofSeconds(9), (v, left) -> v.name().equals("Steve") ? Bar.of(Tint.GREEN, "You're in") : null, () -> { });
        assertEquals(List.of("You're in"), steve.bars());
        assertEquals(List.of(), alex.bars());
    }

    @Test void strangeNumbers() {
        assertEquals(0, Bar.of(Tint.RED, "A").fill(0, 0).fill());
        assertEquals(1, Bar.of(Tint.RED, "A").fill(7, 0).fill());
        assertEquals(0, Bar.of(Tint.RED, "A").fill(-3).fill());
        assertThrows(IllegalArgumentException.class, () -> Bar.of(Tint.RED, "A").parts(5));
    }

    @Test void styleChecks() {
        var theme = Theme.standard();
        assertEquals(List.of(), StyleCheck.sidebar(box("Onimaru"), theme));
        assertEquals(1, StyleCheck.sidebar(box("Onimaru").gap(), theme).size());
        assertEquals(1, StyleCheck.sidebar(box("Onimaru").value("Quest", "bring twelve golden carrots"), theme).size());
        assertEquals(1, StyleCheck.sidebar(box("Onimaru").line(Text.of(Job.LABEL, "gray words")), theme).size());
        var tall = box("Onimaru");
        for (int i = 0; i < 12; i++) tall = tall.value("Line", i);
        assertEquals(1, StyleCheck.sidebar(tall, theme).size());
        assertEquals(1, StyleCheck.bars(Collections.nCopies(4, Bar.of(Tint.RED, "A")), theme).size());
    }
}
