package onimaru.film;

import onimaru.animation.Burst;
import onimaru.animation.Ending;
import onimaru.animation.Facing;
import onimaru.animation.Lane;
import onimaru.animation.Noise;
import onimaru.animation.Point;
import onimaru.animation.Pose;
import onimaru.animation.Run;
import onimaru.animation.Shown;
import onimaru.animation.Timeline;
import onimaru.animation.Turn;
import onimaru.render.GameSounds;
import onimaru.render.Shapes;
import onimaru.text.Words;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The numbers of an animation: what a picture doesn't show. {@code fix} is wrong, {@code look} may be on purpose, {@code facts} are only good to know. */
public record Review(List<String> fix, List<String> look, List<String> facts, List<String> notes) {
    /** One pixel of a block. */
    private static final double PIXEL = 1 / 16d;
    /** Faster than this in one tick looks like a jump. */
    private static final double FAST = .9, SPIN = 60;
    /** How many ticks a sound can be beside what makes it. */
    private static final double BESIDE = 1.25, NEAR = 9, NEARLY = .2;

    /** Something that should be heard: it hits the ground, or it appears. */
    private record Event(double at, String what, double strength) { }

    public static Review of(Timeline timeline, Shapes shapes, GameSounds sounds) {
        var out = new Review(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        out.names(timeline, shapes, sounds);
        for (var lane : timeline.lanes()) { out.motion(lane, timeline); out.floor(lane, shapes); }
        for (int i = 0; i < timeline.lanes().size(); i++) for (int k = i + 1; k < timeline.lanes().size(); k++) out.clip(timeline.lanes().get(i), timeline.lanes().get(k), shapes);
        out.timing(timeline, shapes);
        out.leftovers(timeline);
        return out;
    }

    private void names(Timeline timeline, Shapes shapes, GameSounds sounds) {
        Set<String> wrong = new LinkedHashSet<>(), unsure = new LinkedHashSet<>();
        for (var lane : timeline.lanes()) for (var show : lane.shows()) if (show.shown() != null) {
            var shape = shapes.of(show.shown());
            if (shape.mistake() != null) wrong.add(lane.name() + ": " + shape.mistake());
            shape.notes().forEach(n -> unsure.add(lane.name() + ": " + n + "."));
        }
        for (var b : timeline.bursts()) if (b.type().matches("(minecraft:)?[a-z0-9_]+") && shapes.particle(b.type()).isEmpty()) unsure.add("The particles " + b.type() + " have no picture here. Check the name.");
        if (sounds.any()) for (var n : timeline.noises()) if ((!n.type().contains(":") || n.type().startsWith("minecraft:")) && !sounds.names().contains(n.type().replace("minecraft:", ""))) {
            var closest = Words.closest(n.type(), sounds.names());
            wrong.add("Minecraft " + shapes.version() + " has no sound called " + n.type() + "." + (closest == null ? "" : " Did you mean " + closest + "?"));
        }
        fix.addAll(wrong);
        notes.addAll(unsure);
    }

    /* ---------- moving ---------- */
    private void motion(Lane lane, Timeline timeline) {
        double fastest = 0, spin = 0, off = 0;
        int fastAt = 0, spinAt = 0, row = 0, longest = 0;
        for (int t = lane.from() + 1; t < lane.until(); t++) {
            if (lane.shown(t) == null || lane.shown(t - 1) == null) continue;
            Pose before = lane.played(t - 1), now = lane.played(t);
            if (lane.jumps(t)) { fix.add(lane.name() + " jumps " + blocks(lane.exact(t - .01).far(lane.exact(t))) + " at tick " + t + ". Two files that don't line up, or \"hold\". Fine if it's meant to."); continue; }
            double far = now.at().minus(before.at()).length(), turned = 2 * lane.played(t - .5).turn().degreesTo(now.turn());
            // A dash that takes a few ticks is seen as one. A single big step isn't.
            row = far > FAST ? row + 1 : 0;
            longest = Math.max(longest, row);
            if (far > fastest) { fastest = far; fastAt = t; }
            if (turned > spin) { spin = turned; spinAt = t; }
            off = Math.max(off, Math.max(now.far(lane.exact(t)), lane.played(t - .5).far(lane.exact(t - .5))));
        }
        if (fastest > FAST && (longest < 4 || fastest > 2)) fix.add(lane.name() + " moves " + blocks(fastest) + " in one tick, at tick " + fastAt + ". That looks like a jump.");
        else if (fastest > FAST) look.add(lane.name() + " dashes at up to " + number(fastest) + " blocks a tick for " + longest + " ticks, around tick " + fastAt + ". Give players something to follow, such as a streak.");
        if (spin > SPIN) fix.add(lane.name() + " turns " + Math.round(spin) + " degrees in one tick, at tick " + spinAt + ". That looks like flickering.");
        long told = lane.moves().stream().filter(m -> m.ticks() > 0).count();
        facts.add(lane.name() + ": " + (fastest < .001 ? "stays in place, " : "fastest " + number(fastest) + " blocks a tick (tick " + fastAt + "), ") + told + " messages for " + (lane.until() - lane.from()) + " ticks, at most " + number(off / PIXEL) + " pixels off the curve.");
        if (lane.from() > 0 && size(lane.exact(lane.from())) > .3) look.add(lane.name() + " appears at full size at tick " + lane.from() + ". Growing in over 3 to 6 ticks is softer.");
        if (size(lane.exact(lane.until() - .01)) > .3) look.add(lane.name() + " is still " + number(size(lane.exact(lane.until() - .01))) + " big when it's taken away at tick " + lane.until() + (lane.until() == timeline.length() ? ", the end" : "") + ".");
    }

    /** The middle one of its three sizes: something that's only long can't be seen. */
    static double size(Pose pose) { double x = pose.size().x(), y = pose.size().y(), z = pose.size().z(); return x + y + z - Math.max(x, Math.max(y, z)) - Math.min(x, Math.min(y, z)); }

    /* ---------- clipping ---------- */
    private static List<Box> boxes(Lane lane, Shapes shapes, double tick) {
        var shown = lane.shown(tick);
        var pose = lane.played(tick);
        if (shown == null || size(pose) < .05) return List.of();
        var shape = shapes.of(shown);
        if (lane.facing() == Facing.FIXED) return List.of(Box.of(shape, pose));
        // From wherever someone stands.
        var out = new ArrayList<Box>();
        for (int turn = 0; turn < 180; turn += 45) out.add(Box.of(shape, pose, Turn.degrees(0, turn, 0).then(pose.turn())));
        return out;
    }

    /** Ticks with something in them, such as "3 to 9 and 14". */
    private static final class Ticks {
        private final List<int[]> parts = new ArrayList<>();
        double most;
        void add(int tick, double much) { most = Math.max(most, much); if (!parts.isEmpty() && parts.getLast()[1] >= tick - 1) parts.getLast()[1] = tick; else parts.add(new int[]{tick, tick}); }
        boolean any() { return !parts.isEmpty(); }
        @Override public String toString() { return (parts.size() == 1 && parts.getFirst()[0] == parts.getFirst()[1] ? "tick " : "ticks ") + Words.or(parts.stream().limit(6).map(p -> p[0] == p[1] ? "" + p[0] : p[0] + " to " + p[1]).toList()).replace(" or ", " and "); }
    }

    /** How high its lowest corner is, or very high when it can't be seen. Facing the player turns it around, which keeps the height. */
    private static double lowest(Lane lane, Shapes shapes, double tick) {
        var shown = lane.shown(tick);
        var pose = lane.played(tick);
        return shown == null || size(pose) < .05 ? 1e9 : shapes.of(shown).points().stream().mapToDouble(p -> pose.at().y() + pose.turn().of(p.times(pose.size())).y()).min().orElse(1e9);
    }

    private void floor(Lane lane, Shapes shapes) {
        var ticks = new Ticks();
        for (int t = lane.from(); t < lane.until(); t++) if (lowest(lane, shapes, t) < -.02) ticks.add(t, -lowest(lane, shapes, t));
        if (ticks.any()) (ticks.most > PIXEL ? fix : look).add(lane.name() + " goes " + pixels(ticks.most) + " into the floor at " + ticks + ".");
    }

    private void clip(Lane a, Lane b, Shapes shapes) {
        var ticks = new Ticks();
        boolean front = false;
        for (int t = Math.max(a.from(), b.from()); t < Math.min(a.until(), b.until()); t++) {
            double most = 0;
            List<Box> ones = boxes(a, shapes, t), twos = boxes(b, shapes, t);
            for (var one : ones) for (var two : twos) most = Math.max(most, one.overlap(two));
            // The first box is the one for someone right in front of it.
            front |= !ones.isEmpty() && !twos.isEmpty() && ones.getFirst().overlap(twos.getFirst()) > .02;
            if (most > .02) ticks.add(t, most);
        }
        if (ticks.any()) look.add(a.name() + " and " + b.name() + " are up to " + pixels(ticks.most) + " inside each other at " + ticks + (front ? "" : ", but only for someone who stands beside it") + " (measured with the box around each).");
    }

    /* ---------- timing ---------- */
    private static List<Event> events(Timeline timeline, Shapes shapes) {
        var out = new ArrayList<Event>();
        for (var lane : timeline.lanes()) {
            if (lane.from() > 0) out.add(new Event(lane.from(), lane.name() + " appears", 0));
            var hits = new ArrayList<Event>();
            double step = .05;
            for (double t = lane.from() + 2 * step; t < lane.until() - step; t += step) {
                double before = (lane.exact(t).at().y() - lane.exact(t - step).at().y()) / step, after = (lane.exact(t + step).at().y() - lane.exact(t).at().y()) / step;
                if (before < -.08 && after > before / 4 && (hits.isEmpty() || t - hits.getLast().at > .5) && touches(lane, t, timeline, shapes)) hits.add(new Event(t, lane.name() + " lands", -before));
            }
            double hardest = hits.stream().mapToDouble(Event::strength).max().orElse(0);
            hits.stream().filter(h -> h.strength >= hardest * .7).forEach(out::add);
        }
        return out;
    }

    /** Whether there's something right under it, so it can't be a swing through the air. */
    private static boolean touches(Lane lane, double tick, Timeline timeline, Shapes shapes) {
        if (lowest(lane, shapes, tick) < NEARLY) return true;
        for (var box : boxes(lane, shapes, tick)) {
            var lower = new Box(box.middle().minus(new Point(0, NEARLY, 0)), box.axes(), box.half());
            for (var other : timeline.lanes()) if (other != lane && !other.text()) for (var under : boxes(other, shapes, tick)) if (under.middle().y() < box.middle().y() && lower.overlap(under) > 0) return true;
        }
        return false;
    }

    private void timing(Timeline timeline, Shapes shapes) {
        var events = events(timeline, shapes);
        for (var event : events) if (event.strength > 0) facts.add(event.what + " at tick " + number(event.at) + ", " + number(event.strength) + " blocks a tick.");
        beside(timeline.noises().stream().map(Noise::at).toList(), timeline.noises().stream().map(n -> "The sound " + n.type()).toList(), events);
        beside(timeline.bursts().stream().map(Burst::at).toList(), timeline.bursts().stream().map(b -> "The particles " + b.type()).toList(), events);
        if (timeline.noises().isEmpty()) look.add("There are no sounds in it.");
    }

    /** Finds what comes a little after or before the thing it belongs to. */
    private void beside(List<Integer> at, List<String> names, List<Event> events) {
        var told = new LinkedHashSet<String>();
        for (int i = 0; i < at.size(); i++) {
            int tick = at.get(i);
            var name = names.get(i);
            if (names.stream().filter(name::equals).count() > 2) continue;  // a rhythm
            if (events.stream().anyMatch(e -> Math.abs(e.at - tick) <= BESIDE)) continue;
            Event near = null;
            for (var e : events) {
                // Nothing else is there for it yet.
                boolean alone = at.stream().noneMatch(t -> Math.abs(t - e.at) <= BESIDE);
                double limit = e.strength > 0 ? NEAR : 4;
                if (alone && Math.abs(e.at - tick) <= limit && (near == null || Math.abs(e.at - tick) < Math.abs(near.at - tick) || e.strength > near.strength)) near = e;
            }
            if (near != null) told.add(names.get(i) + " at tick " + tick + " comes " + number(Math.abs(tick - near.at)) + " ticks " + (tick > near.at ? "late" : "early") + ": " + near.what + " at tick " + number(near.at) + ".");
        }
        fix.addAll(told);
    }

    /* ---------- leftovers ---------- */
    /** Plays it like a server does, stops it at every tick, and counts what's still there. */
    private void leftovers(Timeline timeline) {
        int left = 0, most = 0, step = Math.max(1, timeline.length() / 400);
        for (int stop = 0; stop <= timeline.length() + Run.LEAD + 1; stop += step) {
            int[] there = {0, 0};
            var run = new Run(timeline, new Run.Stage() {
                @Override public Run.Prop add(Lane lane, Pose pose) {
                    there[1] = Math.max(there[1], ++there[0]);
                    return new Run.Prop() {
                        @Override public void show(Shown shown) { }
                        @Override public void move(Pose to, int ticks) { }
                        @Override public void ready(int ticks) { }
                        @Override public void remove() { there[0]--; }
                        @Override public boolean there() { return true; }
                    };
                }
                @Override public void burst(Burst burst) { }
                @Override public void noise(Noise noise) { }
            }, false, e -> { });
            for (int i = 0; i < stop; i++) run.tick();
            if (stop <= timeline.length() + Run.LEAD) run.stop(Ending.LEFT);
            left += there[0];
            most = Math.max(most, there[1]);
        }
        if (left > 0) fix.add(left + " displays are left over when it's stopped halfway. This is a mistake in Onimaru.");
        facts.add("Leftover displays: " + left + ", stopped at " + (step == 1 ? "every tick" : "every " + step + " ticks") + ". At most " + most + " at once.");
    }

    private static String number(double n) { return String.format(Locale.US, "%.2f", n).replaceFirst("\\.?0+$", ""); }
    private static String blocks(double n) { return number(n) + (n == 1 ? " block" : " blocks"); }
    private static String pixels(double n) { return number(Math.max(.1, Math.round(n / PIXEL * 10) / 10d)) + " pixels"; }

    /** For reading in the console or by an agent. */
    public String text(Timeline timeline) {
        var out = new StringBuilder(timeline.name() + ", " + timeline.length() + " ticks (" + number(timeline.length() / 20d) + " seconds)\n");
        for (var part : List.of(new Object[]{"To fix", fix}, new Object[]{"To look at", look}, new Object[]{"Numbers", facts}, new Object[]{"Can't be shown", notes})) {
            var lines = (List<?>) part[1];
            if (lines.isEmpty()) { if (part[0].equals("To fix")) out.append("\nNothing to fix in the numbers.\n"); continue; }
            out.append("\n").append(part[0]).append(":\n");
            lines.forEach(l -> out.append("  ").append(l).append("\n"));
        }
        return out.append("\nNot verified against the real game yet.\n").toString();
    }
}
