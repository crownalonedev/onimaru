package onimaru.animation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** One display from its first tick to its last: what it shows, and the straight moves the game is told to make. */
public final class Lane {
    /** At this tick, glide to the pose in so many ticks. 0 is at once. */
    public record Move(int at, int ticks, Pose to) { public int end() { return at + ticks; } }
    /** From this tick on it shows this, or nothing when null. */
    public record Show(int at, Shown shown) { }

    /** How far, in blocks, a corner may be from the exact curve. A third of a pixel. */
    private static final double NEAR = .02;
    /** The longest the game glides something that faces the player. Others could take longer, but this is enough. */
    private static final int LONGEST = 59;

    private final List<Animation.Clip> clips;
    private final Track track;
    private final List<Show> shows = new ArrayList<>();
    private final List<Move> moves = new ArrayList<>();
    /** Where it is when each move starts. */
    private final List<Pose> starts = new ArrayList<>();
    private Pose first;
    private int from = -1, until;

    Lane(List<Animation.Clip> clips, Map<String, ?> values) {
        this.clips = List.copyOf(clips);
        track = clips.getFirst().track();
        String before = null;
        int end = clips.getFirst().start();
        for (var clip : clips) {
            if (clip.start() > end && before != null) { shows.add(new Show(end, null)); before = null; }
            var ticks = new TreeSet<>(List.of(clip.start()));
            clip.track().shows().forEach(k -> ticks.add(clip.start() + k.at()));
            for (int tick : ticks) {
                if (tick >= clip.until()) break;
                var now = clip.track().shown(tick - clip.start());
                if (java.util.Objects.equals(now, before)) continue;
                shows.add(new Show(tick, Animation.shown(track.kind(), now, values)));
                before = now;
            }
            end = clip.until();
        }
        if (before != null) shows.add(new Show(end, null));
        for (int i = 0; i + 1 < shows.size(); i++) if (shows.get(i).shown != null) { if (from < 0) from = shows.get(i).at; until = shows.get(i + 1).at; }
        if (from >= 0) cut();
    }

    /** Whether it's ever visible. */
    boolean ever() { return from >= 0; }

    public String name() { return track.name(); }
    public boolean block() { return track.kind() == Track.Kind.BLOCK; }
    public boolean text() { return track.kind() == Track.Kind.TEXT; }
    public Facing facing() { return track.facing(); }
    /** Whether it's lit up where it's dark. */
    public boolean bright() { return track.bright(); }
    /** The first tick it's visible. */
    public int from() { return from; }
    /** The first tick it's gone for good. */
    public int until() { return until; }
    public Pose first() { return first; }
    public List<Move> moves() { return List.copyOf(moves); }
    public List<Show> shows() { return List.copyOf(shows); }

    /** What it shows, or null. */
    public Shown shown(double tick) {
        Shown now = null;
        for (var show : shows) if (show.at <= tick) now = show.shown;
        return now;
    }

    /** Exactly as the file says. */
    public Pose exact(double tick) { return exact(tick, false); }

    private Pose exact(double tick, boolean before) {
        var now = clips.getFirst();
        for (var clip : clips) if (before ? clip.start() < tick : clip.start() <= tick) now = clip;
        return now.track().pose(tick - now.start(), before);
    }

    /** As the game shows it, from the moves alone. */
    public Pose played(double tick) {
        var now = first;
        for (int i = 0; i < moves.size(); i++) {
            var move = moves.get(i);
            if (move.at > tick) break;
            now = tick >= move.end() ? move.to : starts.get(i).between(move.to, (tick - move.at) / move.ticks, block());
        }
        return now;
    }

    /** The ticks at which a key is, or another clip starts. */
    public TreeSet<Integer> keys() {
        var out = new TreeSet<Integer>();
        for (var clip : clips) {
            out.add(clip.start());
            for (var keys : List.of(clip.track().position(), clip.track().rotation(), clip.track().scale())) for (var key : keys) if (clip.start() + key.at() <= clip.until()) out.add(clip.start() + key.at());
        }
        return out;
    }

    /** Whether it's suddenly somewhere else at this tick. */
    public boolean jumps(int tick) { return before(tick).far(exact(tick)) > 1e-4; }
    private Pose before(int tick) { return exact(tick, true); }

    private void add(int at, int ticks, Pose from, Pose to) { moves.add(new Move(at, ticks, to)); starts.add(from); }

    /** Turns the curves into as few straight moves as look the same. */
    private void cut() {
        var keys = keys();
        first = exact(from);
        var now = first;
        for (int i = 0; i + 1 < shows.size(); i++) {
            if (shows.get(i).shown == null) continue;
            int tick = shows.get(i).at, end = shows.get(i + 1).at;
            if (i > 0 && shows.get(i - 1).shown == null) {              // out of sight, so it can go there early
                var next = exact(tick);
                if (now.far(next) > 1e-4) add(Math.max(shows.get(i - 1).at, tick - 2), 0, now, next);
                now = next;
            }
            while (tick < end) {
                if (now.far(exact(tick)) > 1e-4 && jumps(tick)) {
                    add(tick, 0, now, exact(tick));
                    now = exact(tick);
                    tick++;                                             // it has to be there for a tick before it can go on
                    continue;
                }
                int to = tick;
                boolean still = true;
                while (to < end) {
                    boolean stays = still && now.far(exact(to + .5)) < 1e-6 && now.far(before(to + 1)) < 1e-6;
                    if (to > tick && (still != stays || jumps(to) || !still && (keys.contains(to) || !fits(now, tick, to + 1)))) break;
                    still = stays;
                    to++;
                }
                if (!still) { add(tick, to - tick, now, before(to)); now = before(to); }
                tick = to;
            }
        }
    }

    private boolean fits(Pose start, int from, int to) {
        if (to - from > LONGEST) return false;
        var end = before(to);
        for (double tick = from + .5; tick < to; tick += .5) if (start.between(end, (tick - from) / (to - from), block()).far(exact(tick)) > NEAR) return false;
        return true;
    }
}
