package onimaru.animation;

import onimaru.menu.Icon;
import onimaru.menu.Thing;
import onimaru.text.Template;
import onimaru.text.Text;
import onimaru.text.Words;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** An animation from a file, with everything it plays from other files already in it. */
public final class Animation {
    /** One track for a while. After {@code start} it goes by the track's own time, and after the track's end it stays as it was. */
    record Clip(Track track, int start, int until) {
        Clip later(int ticks) { return new Clip(track, start + ticks, until + ticks); }
        Clip until(int tick) { return new Clip(track, start, tick); }
    }
    private record Placed(int length, List<Clip> clips, List<Burst> bursts, List<Noise> noises, List<Timeline.Beat> beats) {
        static Placed nothing() { return new Placed(0, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()); }
    }

    private final String name;
    private final Placed placed;
    private final Set<String> names;
    private final Map<String, String> preview;

    private Animation(String name, Placed placed, Set<String> names, Map<String, String> preview) { this.name = name; this.placed = placed; this.names = names; this.preview = preview; }

    /** Reads an animation by its name, without {@code .json}. Everything wrong with it is in the {@link AnimationMistakes}. */
    public static Animation read(String name, AnimationFiles files) { return new Loading(files).load(name); }

    /** Reads files that play each other. */
    private static final class Loading {
        private final AnimationFiles files;
        private final Map<String, Animation> done = new HashMap<>();
        private final List<String> open = new ArrayList<>();

        Loading(AnimationFiles files) { this.files = files; }

        Animation load(String name) {
            if (done.containsKey(name)) return done.get(name);
            var text = files.read(name);
            if (text == null) throw new AnimationMistakes(List.of("There's no animation called \"" + name + "\"." + AnimationReader.meant(name, files.names(), "\"", "\"")));
            var reader = new AnimationReader(name);
            var file = reader.read(text);
            if (!reader.problems.isEmpty() || file == null) throw new AnimationMistakes(reader.problems);
            open.add(name);
            var names = new LinkedHashSet<>(file.names());
            var preview = new LinkedHashMap<>(file.preview());
            Placed placed;
            if (file.steps() == null) {
                placed = new Placed(file.length(), file.tracks().stream().map(t -> new Clip(t, 0, file.length())).toList(), file.bursts(), file.noises(), file.moments().entrySet().stream().map(m -> new Timeline.Beat(m.getValue(), m.getKey())).toList());
            } else {
                placed = place(file.steps(), reader, names, preview);
                if (placed.length > AnimationReader.MOST) reader.problem(1, "This takes " + placed.length + " ticks in all. The most is " + AnimationReader.MOST + ".");
                if (!reader.problems.isEmpty()) throw new AnimationMistakes(reader.problems);
            }
            open.removeLast();
            var made = new Animation(name, placed, names, preview);
            done.put(name, made);
            return made;
        }

        private Placed place(AnimationReader.Step step, AnimationReader reader, Set<String> names, Map<String, String> preview) {
            return switch (step) {
                case AnimationReader.Delay d -> new Placed(d.ticks(), List.of(), List.of(), List.of(), List.of());
                case AnimationReader.Play p -> {
                    if (open.contains(p.name())) { reader.problem(p.line(), "\"" + p.name() + "\" plays itself, so it would never end."); yield Placed.nothing(); }
                    if (files.read(p.name()) == null) { reader.problem(p.line(), "There's no animation called \"" + p.name() + "\"." + AnimationReader.meant(p.name(), files.names(), "\"", "\"")); yield Placed.nothing(); }
                    Animation one;
                    try { one = load(p.name()); } catch (AnimationMistakes inside) { open.remove(p.name()); inside.problems().stream().filter(i -> !reader.problems.contains(i)).forEach(reader.problems::add); yield Placed.nothing(); }
                    names.addAll(one.names);
                    one.preview.forEach(preview::putIfAbsent);
                    yield again(one.placed, p.loop());
                }
                case AnimationReader.Group g -> {
                    var parts = new ArrayList<Placed>();
                    for (var s : g.steps()) parts.add(place(s, reader, names, preview));
                    yield again(g.together() ? together(parts) : oneByOne(parts), g.loop());
                }
            };
        }

        private static Placed again(Placed placed, int times) {
            if (times == 1 || placed.length == 0) return placed;
            // Too long is reported by the caller, without making all of it first.
            if ((long) placed.length * times > AnimationReader.MOST) return new Placed((int) Math.min(Integer.MAX_VALUE, (long) placed.length * times), List.of(), List.of(), List.of(), List.of());
            return oneByOne(java.util.Collections.nCopies(times, placed));
        }

        /** What was there stays through a delay, until the next thing plays. */
        private static Placed oneByOne(List<Placed> parts) {
            var out = Placed.nothing();
            long at = 0;
            int before = 0;                                             // where the clips of the last thing that played start in the list
            for (var part : parts) {
                if (at + part.length > AnimationReader.MOST) return new Placed((int) Math.min(Integer.MAX_VALUE, at + part.length), List.of(), List.of(), List.of(), List.of());
                int start = (int) at, end = (int) at + part.length;
                boolean waits = part.clips.isEmpty() && part.bursts.isEmpty() && part.noises.isEmpty();
                if (waits) for (int i = before; i < out.clips.size(); i++) { if (out.clips.get(i).until == start) out.clips.set(i, out.clips.get(i).until(end)); }
                else before = out.clips.size();
                add(out, part, start);
                at = end;
            }
            return new Placed((int) at, out.clips, out.bursts, out.noises, out.beats);
        }

        /** The ones that are done first stay until the longest is. */
        private static Placed together(List<Placed> parts) {
            int length = parts.stream().mapToInt(Placed::length).max().orElse(0);
            var out = Placed.nothing();
            for (var part : parts) {
                int from = out.clips.size();
                add(out, part, 0);
                for (int i = from; i < out.clips.size(); i++) if (out.clips.get(i).until == part.length) out.clips.set(i, out.clips.get(i).until(length));
            }
            return new Placed(length, out.clips, out.bursts, out.noises, out.beats);
        }

        private static void add(Placed to, Placed part, int at) {
            part.clips.forEach(c -> to.clips.add(c.later(at)));
            part.bursts.forEach(b -> to.bursts.add(b.later(at)));
            part.noises.forEach(n -> to.noises.add(n.later(at)));
            part.beats.forEach(b -> to.beats.add(new Timeline.Beat(b.at() + at, b.name())));
        }
    }

    public String name() { return name; }
    /** In ticks. */
    public int length() { return placed.length; }
    /** What the plugin has to fill in, such as [prize]. */
    public Set<String> names() { return Set.copyOf(names); }
    /** What to fill in just to look at it. */
    public Map<String, String> preview() { return Map.copyOf(preview); }

    /** Every item, block, particle and sound it uses, so a server can check that they exist. Names to fill in aren't in it. */
    public Uses uses() {
        var out = new Uses(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>());
        for (var clip : placed.clips) for (var key : clip.track.shows()) if (key.to() != null && clip.track.kind() != Track.Kind.TEXT && !AnimationReader.FILL.matcher(key.to()).matches()) (clip.track.kind() == Track.Kind.ITEM ? out.items : out.blocks).add(key.to());
        placed.bursts.forEach(b -> out.particles.add(b.type()));
        placed.noises.forEach(n -> out.sounds.add(n.type()));
        return out;
    }
    public record Uses(Set<String> items, Set<String> blocks, Set<String> particles, Set<String> sounds) { }

    /**
     * Fills in the names. An item can be an {@link Icon}, a {@link Thing} or a name such as {@code diamond}; a block is a name; a text can be {@link Text} or anything with words.
     */
    public Timeline fill(Map<String, ?> values) {
        for (var given : values.keySet()) if (!names.contains(given)) throw new IllegalArgumentException("The animation " + name + " has no {" + given + "}." + AnimationReader.meant(given, names, "{", "}"));
        for (var needed : names) if (values.get(needed) == null) throw new IllegalArgumentException("The animation " + name + " needs a value for {" + needed + "}: fill(\"" + needed + "\", ...).");
        // The same thing in one file after another stays one thing.
        var lanes = new ArrayList<List<Clip>>();
        placed.clips.stream().sorted(Comparator.comparingInt(Clip::start)).forEach(clip -> {
            for (var lane : lanes) {
                var last = lane.getLast();
                if (last.until <= clip.start && last.track.name().equals(clip.track.name()) && last.track.kind() == clip.track.kind() && last.track.facing() == clip.track.facing() && last.track.bright() == clip.track.bright()) { lane.add(clip); return; }
            }
            lanes.add(new ArrayList<>(List.of(clip)));
        });
        return new Timeline(name, placed.length, lanes.stream().map(l -> new Lane(l, values)).filter(Lane::ever).toList(),
            placed.bursts.stream().sorted(Comparator.comparingInt(Burst::at)).toList(), placed.noises.stream().sorted(Comparator.comparingInt(Noise::at)).toList(),
            placed.beats.stream().sorted(Comparator.comparingInt(Timeline.Beat::at)).toList());
    }

    static Shown shown(Track.Kind kind, String words, Map<String, ?> values) {
        if (words == null) return null;
        if (kind == Track.Kind.TEXT) {
            // Only the file can start a new line. What's filled in can't.
            return new Shown.Words(words.lines().map(Template::of).map(t -> t.fill(t.names().stream().flatMap(n -> java.util.stream.Stream.of(n, words(values.get(n)))).toArray())).toList());
        }
        var fill = AnimationReader.FILL.matcher(words);
        Object value = fill.matches() ? values.get(fill.group(1)) : words;
        if (kind == Track.Kind.BLOCK) return new Shown.Block(String.valueOf(value));
        return switch (value) {
            case Thing thing -> new Shown.Item(thing.icon(), thing.item());
            case Icon icon -> new Shown.Item(icon, null);
            default -> new Shown.Item(Icon.of(String.valueOf(value)), null);
        };
    }

    /** An item in a text goes by its name. */
    private static Object words(Object value) { return value instanceof Icon i ? i.title() : value instanceof Thing t ? t.name() : value; }
}
