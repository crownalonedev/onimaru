package onimaru.paper;

import net.kyori.adventure.text.Component;
import onimaru.hud.Bar;
import onimaru.hud.Countdown;
import onimaru.hud.Sidebar;
import onimaru.menu.Viewer;
import onimaru.message.Announcement;
import onimaru.message.Receiver;
import onimaru.message.Title;
import onimaru.sound.Cue;
import onimaru.sound.Sound;
import onimaru.text.Text;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/** Some players on the server. Words are turned into the game's own once, however many players get them. */
class PaperReceiver implements Receiver {
    private static final Set<String> REPORTED = new HashSet<>();
    private static final Duration FADE = Duration.ofMillis(250);
    /** The game hides an action bar after three seconds and starts fading it before that. */
    private static final int AGAIN = 30;

    final Onimaru onimaru;
    private final Supplier<Collection<? extends Player>> players;
    private final boolean everyone;

    PaperReceiver(Onimaru onimaru, Supplier<Collection<? extends Player>> players, boolean everyone) { this.onimaru = onimaru; this.players = players; this.everyone = everyone; }

    /** A copy, because a list of online players changes when one leaves. Someone who left and came back is a new player to the server, so that one is used. */
    private List<Player> players() {
        var out = new ArrayList<Player>();
        for (var player : players.get()) {
            var now = onimaru.plugin().getServer().getPlayer(player.getUniqueId());
            out.add(now != null ? now : player);
        }
        return out;
    }

    @Override public void tell(Text message) { tell(message, List.of()); }

    @Override public void tell(Text message, List<Text> under) {
        var words = onimaru.items().block(message, under);
        for (var player : players()) player.sendMessage(words);
    }

    @Override public void announce(Announcement news) {
        var words = onimaru.items().lines(news.lines());
        for (var player : players()) player.sendMessage(words);
        play(Cue.ANNOUNCE);
    }

    @Override public void title(Title title) {
        var shown = net.kyori.adventure.title.Title.title(onimaru.items().text(title.words()), title.under() == null ? Component.empty() : onimaru.items().text(title.under()),
            net.kyori.adventure.title.Title.Times.times(FADE, title.stay(), FADE));
        for (var player : players()) player.showTitle(shown);
        if (title.cue() != null) play(title.cue());
    }

    @Override public void actionBar(Text line) {
        var words = onimaru.items().text(line);
        for (var player : players()) { onimaru.bars().remove(player.getUniqueId()); player.sendActionBar(words); }
    }

    @Override public void actionBar(Text line, Duration time) {
        var words = onimaru.items().text(line);
        long ticks = Math.max(1, time.toMillis() / 50);
        for (var player : players()) {
            var mine = new Object();
            var id = player.getUniqueId();
            onimaru.bars().put(id, mine);
            player.sendActionBar(words);
            long[] left = {ticks};
            onimaru.plugin().getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
                left[0] -= AGAIN;
                if (left[0] > 0 && player.isOnline() && onimaru.bars().get(id) == mine) { player.sendActionBar(words); return; }
                if (onimaru.bars().remove(id, mine) && player.isOnline()) player.sendActionBar(Component.empty());
                task.cancel();
            }, Math.min(AGAIN, ticks), AGAIN);
        }
    }

    @Override public void sidebar(Function<Viewer, Sidebar> view) { if (everyone) onimaru.overlay().sidebar(view); else onimaru.overlay().sidebar(players(), view); }
    @Override public void clearSidebar() { if (everyone) onimaru.overlay().sidebar(null); onimaru.overlay().sidebar(players(), null); }
    @Override public void bar(String id, Function<Viewer, Bar> view) { if (everyone) onimaru.overlay().bar(id, view); else onimaru.overlay().bar(players(), id, view); }
    @Override public void hideBar(String id) { if (everyone) onimaru.overlay().hideBar(id); else onimaru.overlay().hideBar(players(), id); }

    @Override public void redraw() { onimaru.overlay().redraw(players()); }

    @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) {
        Object who = everyone ? "everyone" : Set.copyOf(players().stream().map(Player::getUniqueId).toList());
        return onimaru.overlay().countdown(this, List.of(who, id), id, time, bar, done);
    }

    @Override public void play(Cue cue) { play(onimaru.sounds().sound(cue)); }

    @Override public void play(Sound sound) {
        var to = players();
        for (var note : sound.notes()) {
            if (note.after() == 0) play(to, note);
            else onimaru.plugin().getServer().getScheduler().runTaskLater(onimaru.plugin(), () -> play(to, note), note.after());
        }
    }

    /**
     * On the game's own "UI" slider, so players can turn these sounds down by themselves.
     * The sound is attached to the player. One played at a place is rounded to an eighth of a block, which puts it beside the head and in one ear.
     */
    private void play(List<Player> to, Sound.Note note) {
        var key = NamespacedKey.fromString(note.id());
        if (key != null && key.getNamespace().equals(NamespacedKey.MINECRAFT) && Registry.SOUND_EVENT.get(key) == null && REPORTED.add(note.id()))
            onimaru.plugin().getLogger().warning("Minecraft has no sound called " + note.id() + ".");
        if (key == null) return;
        var sound = net.kyori.adventure.sound.Sound.sound(key, net.kyori.adventure.sound.Sound.Source.UI, note.volume(), note.pitch());
        for (var player : to) if (player.isOnline()) player.playSound(sound, net.kyori.adventure.sound.Sound.Emitter.self());
    }
}
