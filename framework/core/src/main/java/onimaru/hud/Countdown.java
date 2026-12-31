package onimaru.hud;

import onimaru.menu.Viewer;
import onimaru.message.Receiver;
import onimaru.sound.Cue;

import java.time.Duration;
import java.util.function.BiFunction;

/** A boss bar that empties until the time is up. Start one with {@link Receiver#countdown}. */
public final class Countdown {
    private final Receiver to;
    private final String id;
    private final BiFunction<Viewer, Duration, Bar> bar;
    private final Runnable done;
    private final long total;
    private long left;
    private boolean running = true;

    /** For {@link Receiver#countdown}, which also makes the time pass. */
    public Countdown(Receiver to, String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) {
        this.to = to;
        this.id = id;
        this.bar = bar;
        this.done = done;
        total = left = Math.max(1, time.plusNanos(999_999_999).toSeconds());
        show();
    }

    public Duration left() { return Duration.ofSeconds(left); }
    public boolean running() { return running; }

    /** Ends it early and takes the bar away. What should happen at the end doesn't happen. */
    public void stop() {
        if (!running) return;
        running = false;
        to.hideBar(id);
    }

    /** One second passed. Onimaru calls this. */
    public void second() {
        if (!running) return;
        if (--left > 0) { show(); return; }
        stop();
        done.run();
    }

    private void show() {
        to.bar(id, v -> { var now = bar.apply(v, left()); return now == null ? null : now.fill(left, total); });
        if (left <= 3) to.play(Cue.TICK);
    }
}
