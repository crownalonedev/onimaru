package onimaru.animation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Plays one timeline on something: a server, or a check without one. Call {@link #tick()} twenty times a second.
 * It only says something when a move starts, and it takes everything away again however it ends.
 */
public final class Run {
    /** Where it plays. */
    public interface Stage {
        /** Adds a display that nobody sees yet. */
        Prop add(Lane lane, Pose pose);
        void burst(Burst burst);
        void noise(Noise noise);
    }

    /** One display. */
    public interface Prop {
        /** Shows this, or hides it when null. */
        void show(Shown shown);
        /** Glides there in so many ticks, or at once with 0. */
        void move(Pose to, int ticks);
        /** Told a tick before a move, because the game needs to know its length before it starts. */
        void ready(int ticks);
        void remove();
        /** False when something else removed it. */
        boolean there();
    }

    /** Things are added this long before they show, so the game knows where they glide from. */
    public static final int LEAD = 2;

    private static final class Part {
        final Lane lane;
        Prop prop;
        int move, show;
        Part(Lane lane) { this.lane = lane; }
    }

    private final Timeline timeline;
    private final Stage stage;
    private final Consumer<Ending> over;
    private final boolean loop;
    private final List<Part> parts = new ArrayList<>();
    private double now = -LEAD, speed = 1;
    private int burst, noise;
    /** Whether displays have to be sent on their way again, after a jump or a change of speed. */
    private boolean again;
    private boolean paused;
    private Ending ending;

    public Run(Timeline timeline, Stage stage, boolean loop, Consumer<Ending> over) {
        this.timeline = timeline;
        this.stage = stage;
        this.loop = loop;
        this.over = over;
        timeline.lanes().forEach(lane -> parts.add(new Part(lane)));
    }

    public double now() { return Math.max(0, now); }
    public boolean paused() { return paused; }
    public double speed() { return speed; }
    /** Null while it plays. */
    public Ending ending() { return ending; }
    public Timeline timeline() { return timeline; }

    public void tick() {
        if (ending != null) return;
        for (var part : parts) if (part.prop != null && !part.prop.there()) { stop(Ending.UNLOADED); return; }
        if (paused) return;
        if (now >= timeline.length()) {
            if (!loop) { due(); stop(Ending.FINISHED); return; }
            due();
            wrap();
        }
        if (again) { again = false; parts.forEach(this::onward); }
        due();
        now += speed;
        // A slow half tick can land just beside the whole one.
        if (Math.abs(now - Math.rint(now)) < 1e-6) now = Math.rint(now);
        parts.forEach(this::ready);
    }

    /** Everything that should have happened by now. */
    private void due() {
        for (var part : parts) {
            var lane = part.lane;
            if (part.prop == null && now >= lane.from() - LEAD && now < lane.until()) part.prop = stage.add(lane, now <= lane.from() ? lane.first() : lane.played(now));
            if (part.prop == null) continue;
            Lane.Move move = null;
            for (; part.move < lane.moves().size() && lane.moves().get(part.move).at() <= now; part.move++) move = lane.moves().get(part.move);
            if (move != null) part.prop.move(move.to(), ticks(move));
            Lane.Show show = null;
            for (; part.show < lane.shows().size() && lane.shows().get(part.show).at() <= now && !(loop && lane.shows().get(part.show).at() >= timeline.length()); part.show++) show = lane.shows().get(part.show);
            if (show != null) part.prop.show(show.shown());
            if (now >= lane.until() && !loop) { part.prop.remove(); part.prop = null; }
        }
        for (; burst < timeline.bursts().size() && timeline.bursts().get(burst).at() <= now; burst++) stage.burst(timeline.bursts().get(burst));
        for (; noise < timeline.noises().size() && timeline.noises().get(noise).at() <= now; noise++) stage.noise(timeline.noises().get(noise));
    }

    /** How long the rest of a move takes at this speed. */
    private int ticks(Lane.Move move) { return move.ticks() == 0 ? 0 : (int) Math.max(0, Math.ceil((move.end() - now) / speed - 1e-6)); }

    /** Says how long the next move takes, if it starts in the next tick. */
    private void ready(Part part) {
        if (part.prop == null) return;
        var moves = part.lane.moves();
        if (part.move < moves.size() && moves.get(part.move).at() <= now) part.prop.ready(ticks(moves.get(part.move)));
    }

    /** The move that's going on, or null. */
    private Lane.Move going(Lane lane) {
        for (var move : lane.moves()) if (move.at() < now && move.end() > now) return move;
        return null;
    }

    private void onward(Part part) {
        var move = part.prop == null ? null : going(part.lane);
        if (move != null) part.prop.move(move.to(), ticks(move));
    }

    /** From the end back to the start. What is the same there simply goes on. */
    private void wrap() {
        double end = now;
        now = 0;
        burst = noise = 0;
        for (var part : parts) {
            var lane = part.lane;
            boolean same = part.prop != null && lane.from() == 0 && lane.until() == timeline.length() && lane.played(end).far(lane.first()) < 1e-3;
            if (!same) place(part); else { part.move = 0; part.show = 0; }
        }
        again = false;
    }

    /** Goes to a tick at once. Particles and sounds before it are left out. */
    public void jump(int tick) {
        if (ending != null) return;
        now = Math.clamp(tick, 0, timeline.length());
        parts.forEach(this::place);
        for (burst = 0; burst < timeline.bursts().size() && timeline.bursts().get(burst).at() < now; ) burst++;
        for (noise = 0; noise < timeline.noises().size() && timeline.noises().get(noise).at() < now; ) noise++;
        again = true;
    }

    private void place(Part part) {
        var lane = part.lane;
        // The last tick is when things go, so a jump to the end shows how it looked right before.
        double look = now >= timeline.length() ? Math.min(now, lane.until() - 1e-6) : now;
        var shown = lane.shown(look);
        if (part.prop == null && shown != null) part.prop = stage.add(lane, lane.played(look));
        for (part.move = 0; part.move < lane.moves().size() && lane.moves().get(part.move).at() < now; ) part.move++;
        for (part.show = 0; part.show < lane.shows().size() && lane.shows().get(part.show).at() <= look; ) part.show++;
        if (part.prop == null) return;
        part.prop.move(look < lane.from() ? lane.first() : lane.played(look), 0);
        part.prop.show(shown);
        var move = going(lane);
        if (move != null) part.prop.ready(ticks(move));
    }

    public void pause() {
        if (paused || ending != null) return;
        paused = true;
        for (var part : parts) if (part.prop != null) part.prop.move(now < part.lane.from() ? part.lane.first() : part.lane.played(now), 0);
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        again = true;
    }

    /** 0.25 is four times as slow. */
    public void speed(double speed) {
        if (!(speed >= .01 && speed <= 10)) throw new IllegalArgumentException("A speed must be 0.01 to 10, not " + speed + ".");
        if (speed == this.speed) return;
        this.speed = speed;
        again = true;
    }

    /** Takes everything away. Does nothing when it's already over. */
    public void stop(Ending why) {
        if (ending != null) return;
        ending = why;
        RuntimeException failed = null;
        for (var part : parts) if (part.prop != null) {
            try { part.prop.remove(); } catch (RuntimeException problem) { failed = problem; }      // the others still have to go
            part.prop = null;
        }
        over.accept(why);
        if (failed != null) throw failed;
    }
}
