package onimaru.animation;

import onimaru.menu.Icon;
import onimaru.text.Color;
import onimaru.text.Shade;
import onimaru.text.Template;
import onimaru.text.Words;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Reads one animation file and collects everything that's wrong with it. JSON is also YAML, whose reader knows the line of everything. */
final class AnimationReader {
    /** Ten minutes. */
    static final int MOST = 12_000;
    static final Pattern FILL = Pattern.compile("\\{([A-Za-z][A-Za-z0-9_-]*)}");
    private static final Pattern MOMENT = Pattern.compile("([a-z][a-z0-9_]*)(?:\\s*([+-])\\s*(\\d+))?"), ID = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+"), BLOCK = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_/]+(\\[[a-z0-9_]+=[a-z0-9_]+(,[a-z0-9_]+=[a-z0-9_]+)*])?");

    /** What a file has: tracks of its own, or steps that play other files. */
    record File(int length, List<Track> tracks, List<Burst> bursts, List<Noise> noises, Map<String, Integer> moments, Map<String, String> preview, Set<String> names, Step steps) { }
    sealed interface Step { }
    record Play(String name, int loop, int line) implements Step { }
    record Delay(int ticks) implements Step { }
    record Group(boolean together, List<Step> steps, int loop) implements Step { }

    private final String file;
    final List<String> problems = new ArrayList<>();
    private final Map<String, Integer> moments = new LinkedHashMap<>();
    /** The names to fill in, and where each one was first used. */
    private final Map<String, Node> names = new LinkedHashMap<>();
    /** The last tick something happens at. */
    private int last;

    AnimationReader(String name) { file = name + ".json"; }

    void problem(int line, String message) { problems.add(file + ", line " + line + ": " + message); }
    private void problem(Node at, String message) { problem(at.getStartMark().getLine() + 1, message); }

    File read(String text) {
        Node root;
        try {
            var options = new LoaderOptions();
            options.setNestingDepthLimit(50);
            options.setMaxAliasesForCollections(0);
            root = new Yaml(options).compose(new StringReader(text.replace('\t', ' ')));
        } catch (MarkedYAMLException e) {
            problem(e.getProblemMark() == null ? 1 : e.getProblemMark().getLine() + 1, "This isn't valid JSON. Look for a missing comma, quote or bracket here or on the line above.");
            return null;
        } catch (RuntimeException e) { problem(1, "This isn't valid JSON."); return null; }
        if (root == null) { problem(1, "The file is empty."); return null; }
        var top = object(root, "An animation", Set.of("format", "length", "moments", "tracks", "particles", "sounds", "preview", "sequence", "parallel"));
        if (top == null) return null;
        if (!top.containsKey("format")) problem(root, "Start the file with \"format\": 1, so later versions know how to read it.");
        else if (whole(top.get("format"), "The format", 1, Integer.MAX_VALUE, 1) != 1) problem(top.get("format"), "This version of Onimaru reads format 1.");
        return top.containsKey("sequence") || top.containsKey("parallel") ? steps(root, top) : tracks(root, top);
    }

    private File steps(Node root, Map<String, Node> top) {
        for (var other : List.of("length", "moments", "tracks", "particles", "sounds", "preview")) if (top.containsKey(other)) problem(top.get(other), "A file that plays others can't have \"" + other + "\" of its own. Put it in one of the files it plays.");
        if (top.containsKey("sequence") && top.containsKey("parallel")) problem(root, "Use \"sequence\" or \"parallel\", and put the other one inside it.");
        boolean together = !top.containsKey("sequence");
        return new File(0, List.of(), List.of(), List.of(), Map.of(), Map.of(), Set.of(), new Group(together, group(top.get(together ? "parallel" : "sequence")), 1));
    }

    private List<Step> group(Node node) {
        var out = new ArrayList<Step>();
        for (var n : list(node, "The steps")) {
            var o = object(n, "A step", Set.of("play", "delay", "sequence", "parallel", "loop"));
            if (o == null) continue;
            var kinds = o.keySet().stream().filter(k -> !k.equals("loop")).toList();
            if (kinds.size() != 1) { problem(n, "A step is one of \"play\", \"delay\", \"sequence\" or \"parallel\"."); continue; }
            int loop = o.containsKey("loop") ? whole(o.get("loop"), "\"loop\"", 1, 1_000, 1) : 1;
            var value = o.get(kinds.getFirst());
            switch (kinds.getFirst()) {
                case "play" -> { var name = text(value, "\"play\""); if (name != null) out.add(new Play(name, loop, value.getStartMark().getLine() + 1)); }
                case "delay" -> { if (o.containsKey("loop")) problem(n, "A delay can't loop. Make it longer instead."); out.add(new Delay(whole(value, "\"delay\"", 1, MOST, 1))); }
                default -> out.add(new Group(kinds.getFirst().equals("parallel"), group(value), loop));
            }
        }
        if (out.isEmpty() && problems.isEmpty()) problem(node, "There's nothing in here to play.");
        return out;
    }

    private File tracks(Node root, Map<String, Node> top) {
        if (top.containsKey("moments")) named(top.get("moments"), "The moments").forEach((name, n) -> {
            if (!name.matches("[a-z][a-z0-9_]*")) problem(n, "Name a moment with small letters, like land or first_hit.");
            moments.put(name, whole(n, "The moment " + name, 0, MOST, 0));
        });
        var tracks = new ArrayList<Track>();
        if (top.containsKey("tracks")) named(top.get("tracks"), "The tracks").forEach((name, n) -> { var track = track(name, n); if (track != null) tracks.add(track); });
        var bursts = new ArrayList<Burst>();
        for (var n : top.containsKey("particles") ? list(top.get("particles"), "The particles") : List.<Node>of()) burst(n, bursts);
        var noises = new ArrayList<Noise>();
        for (var n : top.containsKey("sounds") ? list(top.get("sounds"), "The sounds") : List.<Node>of()) noise(n, noises);
        moments.values().forEach(at -> last = Math.max(last, at));

        int length = last;
        if (top.containsKey("length")) {
            length = whole(top.get("length"), "The length", 1, MOST, Math.max(1, last));
            if (last > length) problem(top.get("length"), "The animation is " + length + " ticks long, but something in it happens at tick " + last + ".");
        }
        if (tracks.isEmpty() && bursts.isEmpty() && noises.isEmpty() && problems.isEmpty()) problem(root, "There's nothing in here to play. Add \"tracks\", \"particles\" or \"sounds\".");
        else if (length < 1 && problems.isEmpty()) problem(root, "Say how long it takes, such as \"length\": 40.");

        var preview = new HashMap<String, String>();
        if (top.containsKey("preview")) named(top.get("preview"), "The preview").forEach((name, n) -> {
            if (names.containsKey(name)) preview.put(name, text(n, "The preview of " + name));
            else if (problems.isEmpty()) problem(n, "Nothing in here uses {" + name + "}." + meant(name, names.keySet(), "{", "}"));
        });
        names.forEach((name, n) -> { if (!preview.containsKey(name)) problem(n, "Add \"preview\": { \"" + name + "\": \"...\" } to this file, so {" + name + "} can be shown before the plugin fills it in."); });
        tracks.sort(java.util.Comparator.comparing(Track::name));
        return new File(length, tracks, bursts, noises, moments, preview, new LinkedHashSet<>(names.keySet()), null);
    }

    private Track track(String name, Node node) {
        var o = object(node, "The track " + name, Set.of("item", "block", "text", "position", "rotation", "scale", "facing", "bright"));
        if (o == null) return null;
        var kinds = List.of("item", "block", "text").stream().filter(o::containsKey).toList();
        if (kinds.size() != 1) { problem(node, "The track " + name + " shows one thing: an \"item\", a \"block\" or a \"text\"."); return null; }
        var kind = Track.Kind.valueOf(kinds.getFirst().toUpperCase(java.util.Locale.ROOT));
        var shown = o.get(kinds.getFirst());
        var shows = shown instanceof ScalarNode ? List.of(new Track.Key<>(0, shown(shown, kind), Ease.HOLD)) : keys(shown, false, n -> shown(n, kind));
        var facing = kind == Track.Kind.TEXT ? Facing.PLAYER : Facing.FIXED;
        if (o.containsKey("facing")) facing = pick(o.get("facing"), "\"facing\"", Map.of("fixed", Facing.FIXED, "player", Facing.PLAYER, "upright", Facing.UPRIGHT), facing);
        boolean bright = o.containsKey("bright") && pick(o.get("bright"), "\"bright\"", Map.of("true", true, "false", false), false);
        return new Track(name, kind, facing, bright, shows, o.containsKey("position") ? keys(o.get("position"), true, n -> point(n, "A position", false)) : List.of(),
            o.containsKey("rotation") ? keys(o.get("rotation"), true, n -> point(n, "A rotation", false)) : List.of(), o.containsKey("scale") ? keys(o.get("scale"), true, n -> scale(n)) : List.of());
    }

    private Point scale(Node node) {
        var size = point(node, "A scale", true);
        if (size.x() < 0 || size.y() < 0 || size.z() < 0) problem(node, "A scale can't be below 0.");
        return size;
    }

    private <T> List<Track.Key<T>> keys(Node node, boolean eased, Function<Node, T> value) {
        var out = new ArrayList<Track.Key<T>>();
        for (var n : list(node, "The keys")) {
            var o = object(n, "A key", eased ? Set.of("at", "to", "ease") : Set.of("at", "to"));
            if (o == null) continue;
            if (!o.containsKey("at") || !o.containsKey("to")) { problem(n, "A key needs \"at\" (when) and \"to\" (what)."); continue; }
            int at = when(o.get("at"));
            if (!out.isEmpty() && at <= out.getLast().at()) problem(n, "This key is at tick " + at + ", but the one before it is at tick " + out.getLast().at() + ". Keys go in order, each at its own tick.");
            out.add(new Track.Key<>(at, value.apply(o.get("to")), o.containsKey("ease") ? pick(o.get("ease"), "\"ease\"", Ease.named(), Ease.LINEAR) : Ease.LINEAR));
        }
        return out;
    }

    /** An item, block or line of text as it's written, or null for nothing. */
    private String shown(Node node, Track.Kind kind) {
        var words = text(node, kind == Track.Kind.TEXT ? "A text" : kind == Track.Kind.ITEM ? "An item" : "A block");
        if (words == null || words.isEmpty() || kind != Track.Kind.TEXT && words.equals("air")) return null;
        if (kind == Track.Kind.TEXT) {
            // Colors end at the end of a line, so every line is right by itself.
            for (var line : words.lines().toList()) try { Template.of(line).names().forEach(n -> names.putIfAbsent(n, node)); } catch (IllegalArgumentException wrong) { problem(node, wrong.getMessage() + (words.contains("\n") ? " Every line of a text needs its own colors." : "")); }
            return words;
        }
        var fill = FILL.matcher(words);
        if (fill.matches()) names.putIfAbsent(fill.group(1), node);
        else if (kind == Track.Kind.BLOCK) { if (!BLOCK.matcher(words).matches()) problem(node, "Not a block: \"" + words + "\". Write it like stone or oak_log[axis=x]."); }
        else try { Icon.of(words); } catch (IllegalArgumentException wrong) { problem(node, wrong.getMessage()); }
        return words;
    }

    private void burst(Node node, List<Burst> out) {
        var o = object(node, "Particles", Set.of("at", "type", "position", "count", "spread", "speed", "color", "size"));
        if (o == null) return;
        if (!o.containsKey("at") || !o.containsKey("type")) { problem(node, "Particles need \"at\" (when) and \"type\" (which)."); return; }
        var type = id(o.get("type"), "particle", "crit");
        Color color = null;
        if (o.containsKey("color")) {
            var words = text(o.get("color"), "A color");
            if (words != null && words.matches("#[0-9A-Fa-f]{6}")) color = Color.hex(words);
            else if (words != null && Shade.named().containsKey(words)) color = Shade.named().get(words).bright();
            else problem(o.get("color"), "Write a color like \"#FF8800\", or as " + Words.or(List.copyOf(Shade.named().keySet())) + ".");
        }
        boolean dust = type != null && type.replace("minecraft:", "").equals("dust");
        if (dust && !o.containsKey("color")) problem(node, "Dust needs a \"color\".");
        if (!dust && type != null && (o.containsKey("color") || o.containsKey("size"))) problem(node, "Only dust has a \"color\" and a \"size\".");
        var position = o.containsKey("position") ? point(o.get("position"), "A position", false) : Point.ZERO;
        var spread = o.containsKey("spread") ? point(o.get("spread"), "The spread", true) : Point.ZERO;
        int count = o.containsKey("count") ? whole(o.get("count"), "The count", 1, 1_000, 1) : 1;
        double speed = o.containsKey("speed") ? number(o.get("speed"), "The speed", 0, 100, 0) : 0, size = o.containsKey("size") ? number(o.get("size"), "The size", .01, 4, 1) : 1;
        for (int at : whens(o.get("at"))) out.add(new Burst(at, type, position, count, spread, speed, color, size));
    }

    private void noise(Node node, List<Noise> out) {
        var o = object(node, "A sound", Set.of("at", "type", "volume", "pitch", "position"));
        if (o == null) return;
        if (!o.containsKey("at") || !o.containsKey("type")) { problem(node, "A sound needs \"at\" (when) and \"type\" (which)."); return; }
        var type = id(o.get("type"), "sound", "block.anvil.land");
        double volume = o.containsKey("volume") ? number(o.get("volume"), "The volume", 0, 10, 1) : 1, pitch = o.containsKey("pitch") ? number(o.get("pitch"), "The pitch", .5, 2, 1) : 1;
        var position = o.containsKey("position") ? point(o.get("position"), "A position", false) : Point.ZERO;
        for (int at : whens(o.get("at"))) out.add(new Noise(at, type, volume, pitch, position));
    }

    private String id(Node node, String what, String example) {
        var words = text(node, "The " + what);
        if (words == null || ID.matcher(words).matches()) return words;
        problem(node, "Not a " + what + " name: \"" + words + "\". Write it like " + example + ".");
        return null;
    }

    /* ---------- values ---------- */
    /** One time, or a list of them. */
    private List<Integer> whens(Node node) { return node instanceof SequenceNode s ? s.getValue().stream().map(this::when).toList() : List.of(when(node)); }

    /** A tick, a moment, or a few ticks before or after a moment. */
    private int when(Node node) {
        var words = node instanceof ScalarNode s ? s.getValue() : "";
        var moment = MOMENT.matcher(words);
        int at = 0;
        if (moment.matches()) {
            var base = moments.get(moment.group(1));
            if (base == null) { problem(node, "There's no moment called \"" + moment.group(1) + "\"." + (moments.isEmpty() ? " Add it to \"moments\"." : meant(moment.group(1), moments.keySet(), "\"", "\""))); return 0; }
            at = base + (moment.group(3) == null ? 0 : Integer.parseInt(moment.group(3)) * (moment.group(2).equals("-") ? -1 : 1));
            if (at < 0) { problem(node, "This is " + -at + " ticks before the start."); at = 0; }
        } else at = whole(node, "\"at\"", 0, MOST, 0);
        last = Math.max(last, at);
        return at;
    }

    private int whole(Node node, String what, int least, int most, int otherwise) {
        double number = number(node, what, least, most, otherwise);
        if (number == Math.rint(number)) return (int) number;
        problem(node, what + " must be a whole number. Time is in ticks, and 20 ticks are a second.");
        return otherwise;
    }

    private double number(Node node, String what, double least, double most, double otherwise) {
        double number;
        try {
            if (!(node instanceof ScalarNode s) || !s.isPlain()) throw new NumberFormatException();
            number = Double.parseDouble(s.getValue());
        } catch (NumberFormatException e) { problem(node, what + " must be a number" + (node instanceof ScalarNode s ? ", not \"" + s.getValue() + "\"." : ".")); return otherwise; }
        if (number >= least && number <= most) return number;
        problem(node, what + " must be " + show(least) + (most == Integer.MAX_VALUE ? " or more" : " to " + show(most)) + ", not " + show(number) + ".");
        return otherwise;
    }

    private static String show(double number) { return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number); }

    /** Three numbers, or one for all three when that makes sense. */
    private Point point(Node node, String what, boolean one) {
        if (one && node instanceof ScalarNode) { double n = number(node, what, -10_000, 10_000, 1); return new Point(n, n, n); }
        if (!(node instanceof SequenceNode s) || s.getValue().size() != 3) { problem(node, what + " is three numbers, like [0, 1.5, 0]" + (one ? ", or one for all three." : ".")); return Point.ZERO; }
        var n = s.getValue().stream().map(v -> number(v, what, -10_000, 10_000, 0)).toList();
        return new Point(n.get(0), n.get(1), n.get(2));
    }

    private <T> T pick(Node node, String what, Map<String, T> from, T otherwise) {
        var words = node instanceof ScalarNode s ? s.getValue() : "";
        if (from.containsKey(words)) return from.get(words);
        var closest = Words.closest(words, from.keySet());
        problem(node, what + " can't be \"" + words + "\"." + (closest != null ? " Did you mean \"" + closest + "\"?" : " It can be " + Words.or(from.keySet().stream().sorted().toList()) + "."));
        return otherwise;
    }

    private String text(Node node, String what) {
        if (node instanceof ScalarNode s) return s.getValue();
        problem(node, what + " must be words in quotes.");
        return null;
    }

    private List<Node> list(Node node, String what) {
        if (node instanceof SequenceNode s) return s.getValue();
        problem(node, what + " must be a list, in [ and ].");
        return List.of();
    }

    private Map<String, Node> named(Node node, String what) {
        if (!(node instanceof MappingNode m)) { problem(node, what + " must be in { and }, each with a name."); return Map.of(); }
        var out = new LinkedHashMap<String, Node>();
        for (var entry : m.getValue()) {
            var name = entry.getKeyNode() instanceof ScalarNode s ? s.getValue() : "";
            if (out.put(name, entry.getValueNode()) != null) problem(entry.getKeyNode(), "\"" + name + "\" is in here twice.");
        }
        return out;
    }

    private Map<String, Node> object(Node node, String what, Set<String> known) {
        if (!(node instanceof MappingNode m)) { problem(node, what + " must be in { and }."); return null; }
        for (var entry : m.getValue()) if (entry.getKeyNode() instanceof ScalarNode s && !known.contains(s.getValue()))
            problem(s, "\"" + s.getValue() + "\" isn't known here." + (Words.closest(s.getValue(), known) != null ? meant(s.getValue(), known, "\"", "\"") : " " + what + " can have " + Words.or(known.stream().sorted().toList()).replace(" or ", " and ") + "."));
        return named(node, what);
    }

    static String meant(String word, Collection<String> known, String before, String after) {
        var closest = Words.closest(word, known);
        return closest == null ? "" : " Did you mean " + before + closest + after + "?";
    }
}
