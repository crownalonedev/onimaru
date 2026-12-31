package onimaru.paper;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.hud.*;
import onimaru.hud.Bar.Tint;
import onimaru.text.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.DisplaySlot;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ScreenOnAServerTest {
    ServerMock server;
    PlayerMock steve, alex;
    JavaPlugin plugin;
    Onimaru onimaru;

    @BeforeEach void start() { server = MockBukkit.mock(); steve = server.addPlayer("Steve"); alex = server.addPlayer("Alex"); plugin = MockBukkit.createMockPlugin(); onimaru = Onimaru.start(plugin); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    static String words(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }
    /** The sidebar in the order the game shows it. */
    static List<String> sidebar(PlayerMock p) {
        var board = p.getScoreboard();
        var objective = board.getObjective(DisplaySlot.SIDEBAR);
        if (objective == null) return List.of();
        var out = new ArrayList<>(List.of(words(objective.displayName())));
        board.getEntries().stream().filter(e -> objective.getScore(e).isScoreSet()).sorted(Comparator.comparingInt(e -> -objective.getScore(e).getScore())).forEach(e -> out.add(words(board.getEntryTeam(e).prefix())));
        return out;
    }
    static List<String> bars(PlayerMock p) { return p.getBossBars().stream().map(b -> words(b.name())).sorted().toList(); }
    static Sidebar box(String title, Object... values) { var s = Sidebar.of(title, Shade.ORANGE); for (var v : values) s = s.value("V", v); return s; }

    @Test void followsWhatChanges() {
        int[] coins = {5};
        onimaru.viewer(steve).sidebar(v -> coins[0] > 6 ? box("Coins", coins[0]) : box("Coins", coins[0], "x", "y"));
        assertEquals(List.of("Coins", "V: 5", "V: x", "V: y"), sidebar(steve));
        assertEquals(List.of(), sidebar(alex));
        var board = steve.getScoreboard();
        coins[0] = 7;
        server.getScheduler().performTicks(20);
        assertEquals(List.of("Coins", "V: 7"), sidebar(steve));
        coins[0] = 6;
        server.getScheduler().performTicks(20);
        assertEquals(List.of("Coins", "V: 6", "V: x", "V: y"), sidebar(steve));
        assertSame(board, steve.getScoreboard());
    }

    @Test void everyoneIncludesWhoJoinsLater() {
        onimaru.everyone().sidebar(v -> box(v.name()));
        onimaru.everyone().bar("event", Bar.of(Tint.PINK, "Event"));
        var kim = server.addPlayer("Kim");
        assertEquals(List.of("Kim"), sidebar(kim));
        assertEquals(List.of("Event"), bars(kim));
        onimaru.everyone().hideBar("event");
        onimaru.everyone().clearSidebar();
        for (var p : List.of(steve, alex, kim)) { assertEquals(List.of(), sidebar(p)); assertEquals(List.of(), bars(p)); }
    }

    @Test void aTeamsOwnAndBack() {
        var before = steve.getScoreboard();
        onimaru.everyone().sidebar(v -> box("Lobby"));
        onimaru.all(List.of(steve)).sidebar(v -> box("Game"));
        assertEquals(List.of("Game"), sidebar(steve));
        assertEquals(List.of("Lobby"), sidebar(alex));
        onimaru.viewer(steve).clearSidebar();
        assertEquals(List.of("Lobby"), sidebar(steve));
        onimaru.viewer(steve).sidebar(v -> null);
        assertSame(before, steve.getScoreboard());
        assertEquals(List.of("Lobby"), sidebar(alex));
    }

    @Test void moreLinesThanFit() {
        onimaru.viewer(steve).sidebar(v -> box("Many", new Object[20]));
        assertEquals(16, sidebar(steve).size());
    }

    @Test void barsAreChangedNotReplaced() {
        var viewer = onimaru.viewer(steve);
        viewer.bar("boss", Bar.of(Tint.RED, "Shogun").fill(.5).parts(10));
        var bar = steve.getBossBars().iterator().next();
        assertEquals(BossBar.Overlay.NOTCHED_10, bar.overlay());
        viewer.bar("boss", Bar.of(Tint.BLUE, "Shogun").fill(.25));
        assertSame(bar, steve.getBossBars().iterator().next());
        assertEquals(.25f, bar.progress());
        assertEquals(BossBar.Color.BLUE, bar.color());
        viewer.hideBar("boss");
        assertEquals(List.of(), bars(steve));
    }

    @Test void countdownsFinishOnce() {
        var done = new ArrayList<String>();
        onimaru.everyone().countdown("restart", Duration.ofSeconds(3), left -> Bar.of(Tint.RED, "Restart in " + left.toSeconds()), () -> done.add("old"));
        onimaru.everyone().countdown("restart", Duration.ofSeconds(3), left -> Bar.of(Tint.RED, "Restart in " + left.toSeconds()), () -> done.add("restart"));
        server.getScheduler().performTicks(20);
        assertEquals(List.of("Restart in 2"), bars(steve));
        var kim = server.addPlayer("Kim");
        assertEquals(List.of("Restart in 2"), bars(kim));
        server.getScheduler().performTicks(100);
        assertEquals(List.of("restart"), done);
        assertEquals(List.of(), bars(kim));
    }

    @Test void aBrokenViewIsLoggedOnceAndHidden() {
        var logged = new ArrayList<String>();
        plugin.getLogger().addHandler(new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) { logged.add(r.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        onimaru.everyone().bar("fine", Bar.of(Tint.RED, "Fine"));
        onimaru.everyone().sidebar(v -> { throw new IllegalStateException("oops"); });
        server.getScheduler().performTicks(100);
        assertEquals(1, logged.size());
        assertEquals(List.of("Fine"), bars(steve));
    }

    @Test void leavingAndStoppingCleansUp() {
        var before = alex.getScoreboard();
        onimaru.everyone().bar("event", Bar.of(Tint.PINK, "Event"));
        onimaru.everyone().sidebar(v -> box("Lobby"));
        onimaru.viewer(steve).bar("own", Bar.of(Tint.PINK, "Own"));
        steve.disconnect();
        steve.reconnect();
        assertEquals(List.of("Event"), bars(steve));
        // Paper sends this just before a plugin turns off. The pretend server leaves it out.
        server.getPluginManager().callEvent(new org.bukkit.event.server.PluginDisableEvent(plugin));
        assertSame(before, alex.getScoreboard());
        assertEquals(List.of(), bars(alex));
    }

    /** While someone leaves, the server still counts them as online, and games hide bars and stop countdowns right then. */
    @Test void leavingInTheMiddleOfAGame() {
        class Quits implements org.bukkit.event.Listener {
            @org.bukkit.event.EventHandler void first(org.bukkit.event.player.PlayerQuitEvent e) { onimaru.everyone().hideBar("game"); onimaru.viewer(e.getPlayer()).bar("own", Bar.of(Tint.RED, "Own")); }
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR) void last(org.bukkit.event.player.PlayerQuitEvent e) { onimaru.viewer(e.getPlayer()).clearSidebar(); }
        }
        server.getPluginManager().registerEvents(new Quits(), plugin);
        onimaru.everyone().sidebar(v -> box("Lobby"));
        onimaru.everyone().bar("game", Bar.of(Tint.RED, "Game"));
        steve.disconnect();
        server.getScheduler().performTicks(20);
        assertFalse(onimaru.overlay().knows(steve.getUniqueId()));
        steve.setScoreboard(server.getScoreboardManager().getMainScoreboard());         // a real server gives them a new screen
        steve.reconnect();
        assertEquals(List.of("Lobby"), sidebar(steve));
        assertEquals(List.of(), bars(steve));
    }

    /** A real server makes a new player object each time someone joins. */
    @Test void aCountdownIsBackAfterRejoining() {
        var done = new ArrayList<String>();
        onimaru.everyone().sidebar(v -> box("Lobby"));
        onimaru.viewer(steve).countdown("race", Duration.ofSeconds(10), left -> Bar.of(Tint.YELLOW, "Race in " + left.toSeconds()), () -> { done.add("go"); onimaru.viewer(steve).tell(Text.of(Job.LABEL, "Go")); });
        steve.disconnect();
        server.getScheduler().performTicks(40);
        var again = new PlayerMock(server, "Steve", steve.getUniqueId());
        server.addPlayer(again);
        server.getScheduler().performTicks(20);
        assertEquals(List.of("Race in 7"), bars(again));
        assertEquals(List.of("Lobby"), sidebar(again));
        server.getScheduler().performTicks(140);
        assertEquals(List.of("go"), done);
        assertEquals(List.of(), bars(again));
        assertEquals("Go", words(again.nextComponentMessage()));
    }

    @Test void redrawsAtOnce() {
        int[] blocks = {0};
        onimaru.everyone().sidebar(v -> box("Race", blocks[0]));
        blocks[0]++;
        onimaru.viewer(steve).redraw();
        assertEquals(List.of("Race", "V: 1"), sidebar(steve));
        assertEquals(List.of("Race", "V: 0"), sidebar(alex));
    }

    @Test void nothingRunsWhenNothingIsShown() {
        server.getScheduler().performTicks(1);                              // the one look at the animations when the server starts
        assertEquals(0, server.getScheduler().getPendingTasks().size());
        onimaru.viewer(steve).bar("a", Bar.of(Tint.RED, "A"));
        assertEquals(1, server.getScheduler().getPendingTasks().size());
        onimaru.viewer(steve).hideBar("a");
        server.getScheduler().performTicks(20);
        assertEquals(0, server.getScheduler().getPendingTasks().size());
    }
}
