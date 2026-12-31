package onimaru.text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A line of text that server owners can change: {@code You bought <aqua><b>{item}</b></aqua> for <money>{price}</money>.}
 * What is filled in is never read as colors, so a player's words can't change how a message looks.
 */
public final class Template {
    private static final Pattern TAG = Pattern.compile("<(/?)([A-Za-z_]+|#[0-9A-Fa-f]{6})>|\\{([A-Za-z][A-Za-z0-9_-]*)}"), OLD = Pattern.compile("(?:^|\\s)[&§]([0-9a-fk-or])\\S");
    private static final Map<String, Job> JOBS = Map.of("label", Job.LABEL, "value", Job.VALUE, "money", Job.MONEY, "action", Job.ACTION, "danger", Job.DANGER, "confirm", Job.CONFIRM, "quiet", Job.QUIET);
    /** What a server owner needs to know to write one. */
    public static final String HELP = "Colors in text: <" + String.join(">, <", Shade.named().keySet()) + "> or <#FF8800>, and <b> for bold. End one with </red>.";

    private record Style(String tag, Job job, Shade shade, Color custom, boolean bold) { }
    /** Words, or the name of something to fill in. */
    private record Piece(String words, String name, Style style) { }

    private final Job usual;
    private final boolean loose;
    private final String words;
    private final List<Piece> pieces = new ArrayList<>();
    private final Set<String> names = new LinkedHashSet<>();

    private Template(Job usual, String words, boolean loose) { this.usual = usual; this.words = words; this.loose = loose; read(); }

    /** Words without a tag are {@link Job#LABEL}, as in most chat messages. */
    public static Template of(String words) { return of(Job.LABEL, words); }
    /** The job is for words without a tag, such as {@code Job.DANGER} for a whole error. */
    public static Template of(Job usual, String words) { return new Template(usual, words, false); }
    /** For a line the plugin knows nothing about, such as one in a kit the owner added: a name without a value is shown as it is written. */
    public static Template loose(String words) { return new Template(Job.LABEL, words, true); }

    /** The same place with other words. They can leave names out, but not use new ones. The message of the exception is for the server owner. */
    public Template change(String words) {
        var changed = new Template(usual, words, loose);
        for (var name : changed.names) if (!names.contains(name)) {
            var closest = Words.closest(name, names);
            throw new IllegalArgumentException("{" + name + "} isn't known here. " + (closest != null ? "Did you mean {" + closest + "}?" : names.isEmpty() ? "This text has nothing to fill in." : "There is " + Words.or(names.stream().map(n -> "{" + n + "}").toList()).replace(" or ", " and ") + "."));
        }
        return changed;
    }

    /** The same job for other words, whatever names they use. */
    public Template like(String words) { return new Template(usual, words, loose); }

    /** The finished line: {@code fill("item", Text.name("Diamond", Shade.AQUA), "price", "$120")}. A {@link Text} keeps its own colors, anything else takes the ones around it. */
    public Text fill(Object... namesAndValues) {
        if (namesAndValues.length % 2 != 0) throw new IllegalArgumentException("Every name needs a value: fill(\"item\", name, \"price\", price).");
        var values = new HashMap<String, Object>();
        for (int i = 0; i < namesAndValues.length; i += 2) values.put((String) namesAndValues[i], namesAndValues[i + 1]);
        var parts = new ArrayList<Text.Part>();
        for (var piece : pieces) {
            if (piece.name != null && !loose && !values.containsKey(piece.name)) throw new IllegalArgumentException("\"" + words + "\" needs a value for {" + piece.name + "}.");
            var value = piece.name == null ? piece.words : values.getOrDefault(piece.name, "{" + piece.name + "}");
            if (value instanceof Text text) parts.addAll(text.parts());
            else parts.add(new Text.Part(String.valueOf(value), piece.style.job, piece.style.shade, piece.style.custom, piece.style.bold, false, null));
        }
        return new Text(parts);
    }

    /** As it's written, with tags. */
    public String words() { return words; }
    /** What it has to fill in, such as [item, price]. */
    public Set<String> names() { return Set.copyOf(names); }

    private void read() {
        var old = OLD.matcher(words);
        if (old.find()) throw new IllegalArgumentException("Colors are written like <red> here, not &" + old.group(1) + ".");
        var open = new ArrayList<>(List.of(new Style("", usual, null, null, false)));
        int at = 0;
        for (var m = TAG.matcher(words); m.find(); at = m.end()) {
            if (m.start() > at) pieces.add(new Piece(words.substring(at, m.start()), null, open.getLast()));
            if (m.group(3) != null) { names.add(m.group(3)); pieces.add(new Piece(null, m.group(3), open.getLast())); continue; }
            var tag = m.group(2).toLowerCase(Locale.ROOT);
            if (m.group(1).isEmpty()) { open.add(style(tag, open.getLast())); continue; }
            int from = open.size() - 1;
            while (from > 0 && !open.get(from).tag.equalsIgnoreCase(tag)) from--;
            if (from == 0) throw new IllegalArgumentException("</" + tag + "> ends something that never started.");
            open.subList(from, open.size()).clear();
        }
        if (at < words.length()) pieces.add(new Piece(words.substring(at), null, open.getLast()));
    }

    private static Style style(String tag, Style now) {
        if (tag.equals("b")) return new Style(tag, now.job == Job.HEADING ? Job.NAME : now.job, now.shade, now.custom, true);
        if (tag.startsWith("#")) return new Style(tag, Job.CUSTOM, null, Color.hex(tag), now.bold);
        var shade = Shade.named().get(tag);
        if (shade != null) return new Style(tag, now.bold ? Job.NAME : Job.HEADING, shade, null, now.bold);
        var job = JOBS.get(tag);
        if (job != null) return new Style(tag, job, null, null, now.bold);
        Collection<String> all = new ArrayList<>(Shade.named().keySet());
        all.addAll(JOBS.keySet());
        var closest = Words.closest(tag, all);
        throw new IllegalArgumentException("There's no <" + tag + ">. " + (closest != null ? "Did you mean <" + closest + ">?" : "The colors are " + Words.or(List.copyOf(Shade.named().keySet())) + "."));
    }

    @Override public boolean equals(Object other) { return other instanceof Template t && t.usual == usual && t.words.equals(words); }
    @Override public int hashCode() { return words.hashCode(); }
    @Override public String toString() { return words; }
}
