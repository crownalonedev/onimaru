package onimaru.test;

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

import java.time.Duration;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Several pretend players who are told the same things. */
record PretendGroup(List<PretendPlayer> players, boolean everyone) implements Receiver {
    @Override public void tell(Text message) { players.forEach(p -> p.tell(message)); }
    @Override public void tell(Text message, List<Text> under) { players.forEach(p -> p.tell(message, under)); }
    @Override public void title(Title title) { players.forEach(p -> p.title(title)); }
    @Override public void actionBar(Text line) { players.forEach(p -> p.actionBar(line)); }
    @Override public void actionBar(Text line, Duration time) { players.forEach(p -> p.actionBar(line, time)); }
    @Override public void announce(Announcement news) { players.forEach(p -> p.announce(news)); }
    @Override public void sidebar(Function<Viewer, Sidebar> view) { players.forEach(p -> p.sidebar(view, everyone)); }
    @Override public void clearSidebar() { players.forEach(p -> p.clearSidebar(everyone)); }
    @Override public void bar(String id, Function<Viewer, Bar> view) { players.forEach(p -> p.bar(id, view, everyone)); }
    @Override public void hideBar(String id) { players.forEach(p -> p.hideBar(id, everyone)); }

    /** Pretend players always see the newest values. */
    @Override public void redraw() { }

    @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) {
        players.stream().flatMap(p -> p.counting.stream()).filter(c -> c.id.equals(id) && c.group.equals(this)).toList().forEach(c -> c.countdown.stop());
        return new Counting(this, id, time, bar, done).countdown;
    }

    /** A countdown that follows whichever of its players got the furthest with {@code pass}. */
    static final class Counting {
        private final PretendGroup group;
        private final String id;
        private final Countdown countdown;
        private final List<Duration> started;
        private long seconds;

        Counting(PretendGroup group, String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) {
            this.group = group;
            this.id = id;
            started = group.players.stream().map(PretendPlayer::now).toList();
            countdown = new Countdown(group, id, time, bar, done);
            group.players.forEach(p -> p.counting.add(this));
        }

        void update() {
            long now = 0;
            for (int i = 0; i < started.size(); i++) now = Math.max(now, group.players.get(i).clock.minus(started.get(i)).toSeconds());
            while (seconds < now && countdown.running()) {
                seconds++;
                // What happens now happens at this moment for all of them, also for players whose test didn't let time pass yet.
                for (int i = 0; i < started.size(); i++) group.players.get(i).moment = started.get(i).plusSeconds(seconds);
                try { countdown.second(); } finally { group.players.forEach(p -> p.moment = null); }
            }
            if (!countdown.running()) group.players.forEach(p -> p.counting.remove(this));
        }
    }

    @Override public void play(Cue cue) { players.forEach(p -> p.play(cue)); }
    @Override public void play(Sound sound) { players.forEach(p -> p.play(sound)); }
}
