package onimaru.paper;

import net.kyori.adventure.bossbar.BossBar;
import onimaru.hud.Bar;
import onimaru.hud.Countdown;
import onimaru.hud.Sidebar;
import onimaru.menu.Viewer;
import onimaru.message.Receiver;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;

/** The sidebar and boss bars of every player. Once a second it asks what they should say, and only sends what changed. */
final class Overlay implements Listener {
    /** What one player has: views of their own, and what's on their screen now. */
    private static final class Mine {
        private Function<Viewer, Sidebar> sidebar;
        private final Map<String, Function<Viewer, Bar>> bars = new LinkedHashMap<>();
        private final Board board;
        private final Map<String, Bar> drawn = new HashMap<>();
        private final Map<String, BossBar> shown = new HashMap<>();
        private Mine(Player player) { board = new Board(player); }
    }

    private final Onimaru onimaru;
    private Function<Viewer, Sidebar> sidebar;
    private final Map<String, Function<Viewer, Bar>> bars = new LinkedHashMap<>();
    private final Map<UUID, Mine> players = new HashMap<>();
    private final Map<Object, Countdown> countdowns = new HashMap<>();
    /** Views that failed, so a broken one is logged once and not every second. */
    private final Set<Object> reported = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean ticking;

    Overlay(Onimaru onimaru) { this.onimaru = onimaru; }

    void sidebar(Function<Viewer, Sidebar> view) { sidebar = view; drawAll(); }
    void sidebar(List<Player> to, Function<Viewer, Sidebar> view) { change(to, mine -> mine.sidebar = view, this::draw); }

    void bar(String id, Function<Viewer, Bar> view) { bars.put(id, view); drawAll(id); }
    void bar(List<Player> to, String id, Function<Viewer, Bar> view) { change(to, mine -> mine.bars.put(id, view), player -> draw(player, id)); }

    void hideBar(String id) {
        bars.remove(id);
        players.values().forEach(mine -> mine.bars.remove(id));
        drawAll(id);
    }

    /** One for everyone keeps being hidden for these players. */
    void hideBar(List<Player> to, String id) { change(to, mine -> { if (bars.containsKey(id)) mine.bars.put(id, v -> null); else mine.bars.remove(id); }, player -> draw(player, id)); }

    Countdown countdown(Receiver to, Object key, String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) {
        var before = countdowns.remove(key);
        if (before != null) before.stop();
        var countdown = new Countdown(to, id, time, bar, done);
        countdowns.put(key, countdown);
        onimaru.plugin().getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
            try { countdown.second(); } catch (RuntimeException problem) {
                countdown.stop();
                onimaru.plugin().getLogger().log(Level.SEVERE, "The countdown \"" + id + "\" failed", problem);
            }
            if (countdown.running()) return;
            countdowns.remove(key, countdown);
            task.cancel();
        }, 20, 20);
        return countdown;
    }

    /** After the colors changed. */
    void forget() {
        for (var mine : players.values()) { mine.board.forget(); mine.drawn.clear(); }
        drawAll();
    }

    private interface Change { void to(Mine mine); }

    private void change(List<Player> to, Change change, Consumer<Player> draw) {
        for (var player : to) {
            if (!player.isOnline()) continue;                       // a team can still list someone who left
            change.to(players.computeIfAbsent(player.getUniqueId(), id -> new Mine(player)));
            draw.accept(player);
        }
        keepGoing();
    }

    private void drawAll() {
        onimaru.plugin().getServer().getOnlinePlayers().forEach(this::draw);
        keepGoing();
    }

    private void drawAll(String bar) {
        onimaru.plugin().getServer().getOnlinePlayers().forEach(player -> draw(player, bar));
        keepGoing();
    }

    /** Only one bar, so a hit on a boss doesn't draw every sidebar too. */
    private void draw(Player player, String bar) {
        var mine = players.get(player.getUniqueId());
        if (mine == null) { draw(player); return; }
        show(player, mine, bar, ask(mine.bars.getOrDefault(bar, bars.get(bar)), onimaru.viewer(player)));
    }

    private void draw(Player player) {
        var id = player.getUniqueId();
        var mine = players.get(id);
        if (mine == null) {
            if (sidebar == null && bars.isEmpty()) return;
            players.put(id, mine = new Mine(player));
        }
        var viewer = onimaru.viewer(player);
        var now = mine;
        mine.board.show(onimaru.items(), ask(mine.sidebar != null ? mine.sidebar : sidebar, viewer));
        var views = new LinkedHashMap<>(bars);
        views.putAll(mine.bars);
        for (var old : List.copyOf(mine.shown.keySet())) if (!views.containsKey(old)) show(player, mine, old, null);
        views.forEach((name, view) -> show(player, now, name, ask(view, viewer)));
        if (mine.sidebar == null && sidebar == null && views.isEmpty()) players.remove(id);
    }

    private void show(Player player, Mine mine, String id, Bar bar) {
        var shown = mine.shown.get(id);
        if (bar == null) {
            if (shown == null) return;
            player.hideBossBar(shown);
            mine.shown.remove(id);
            mine.drawn.remove(id);
            return;
        }
        if (bar.equals(mine.drawn.put(id, bar))) return;
        var words = onimaru.items().text(bar.words());
        var tint = BossBar.Color.valueOf(bar.tint().name());
        var parts = bar.parts() == 1 ? BossBar.Overlay.PROGRESS : BossBar.Overlay.valueOf("NOTCHED_" + bar.parts());
        if (shown != null) { shown.name(words).progress((float) bar.fill()).color(tint).overlay(parts); return; }
        mine.shown.put(id, shown = BossBar.bossBar(words, (float) bar.fill(), tint, parts));
        player.showBossBar(shown);
    }

    private <T> T ask(Function<Viewer, T> view, Viewer viewer) {
        if (view == null) return null;
        try { return view.apply(viewer); } catch (RuntimeException problem) {
            if (reported.add(view)) onimaru.plugin().getLogger().log(Level.SEVERE, "A sidebar or boss bar couldn't be drawn for " + viewer.name(), problem);
            return null;
        }
    }

    private void keepGoing() {
        if (ticking || nothing() || !onimaru.plugin().isEnabled()) return;
        ticking = true;
        onimaru.plugin().getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
            players.keySet().removeIf(id -> onimaru.plugin().getServer().getPlayer(id) == null);
            drawAll();
            if (!nothing()) return;
            ticking = false;
            task.cancel();
        }, 20, 20);
    }

    /** Whether this player has anything, for tests. */
    boolean knows(UUID id) { return players.containsKey(id); }
    void redraw(List<Player> to) { to.forEach(this::draw); }

    private boolean nothing() { return sidebar == null && bars.isEmpty() && players.isEmpty(); }

    /** While someone leaves, other plugins can still show them things. Coming back starts with an empty screen. */
    @EventHandler(priority = EventPriority.LOWEST)
    void forget(PlayerJoinEvent event) { players.remove(event.getPlayer().getUniqueId()); }

    @EventHandler(priority = EventPriority.MONITOR)
    void join(PlayerJoinEvent event) { draw(event.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR)
    void quit(PlayerQuitEvent event) {
        var mine = players.remove(event.getPlayer().getUniqueId());
        if (mine != null) mine.shown.values().forEach(event.getPlayer()::hideBossBar);
    }

    @EventHandler
    void disable(PluginDisableEvent event) {
        if (event.getPlugin() != onimaru.plugin()) return;
        for (var player : onimaru.plugin().getServer().getOnlinePlayers()) {
            var mine = players.remove(player.getUniqueId());
            if (mine == null) continue;
            mine.board.show(onimaru.items(), null);
            mine.shown.values().forEach(player::hideBossBar);
        }
    }
}
