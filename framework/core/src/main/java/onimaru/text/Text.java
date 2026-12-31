package onimaru.text;

import onimaru.menu.Viewer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/** One line of text, made of parts that know their job rather than their color. */
public record Text(List<Part> parts) {
    public static final Text BLANK = of(Job.LABEL, " ");

    /** The shade is only used by jobs that take their category's color; the custom color only by {@link Job#CUSTOM}. {@code struck} has a line through it; {@code touch} may be null. */
    public record Part(String words, Job job, Shade shade, Color custom, boolean bold, boolean struck, Touch touch) {
        public Part {
            if (job == Job.CUSTOM && custom == null) throw new IllegalArgumentException("A custom part needs its color. Use Text.custom.");
            words = words.replace("§", "").replace('\n', ' ');         // a player's words must not be able to change colors or fake a new line
        }

        private Part touch(Touch touch) { return new Part(words, job, shade, custom, bold, struck, touch); }
    }

    public Text { parts = List.copyOf(parts); }

    public static Text of(Job job, String words) { return one(words, job, null, null, false); }
    public static Text bold(Job job, String words) { return one(words, job, null, null, true); }
    public static Text name(String words, Shade shade) { return one(words, Job.NAME, shade, null, true); }
    public static Text heading(String words, Shade shade) { return one(words, Job.HEADING, shade, null, false); }
    public static Text title(String words) { return of(Job.TITLE, words); }
    public static Text titleName(String words, Shade shade) { return one(words, Job.TITLE_NAME, shade, null, true); }
    /** A hand-picked color. Use a job instead whenever one fits. */
    public static Text custom(String words, Color color) { return one(words, Job.CUSTOM, null, color, false); }

    /** The name in front of a plugin's messages: "Shop » ". */
    public static Text tag(String name, Shade shade) { return name(name, shade).plus(Job.QUIET, " » "); }

    /** A button in chat, such as {@code button("Accept", Job.CONFIRM, "to accept", v -> …)}. {@code what} finishes the sentence "Click ...". It works once for each player, for five minutes. */
    public static Text button(String words, Job job, String what, Consumer<Viewer> run) { return bold(job, "[" + words + "]").touch(List.of(hint(what)), new Touch.Run(run)); }

    /** Words that open a website. The game asks the player first. */
    public static Text link(String words, String address) {
        if (!address.matches("https?://\\S+")) throw new IllegalArgumentException("Not a web address: \"" + address + "\".");
        return of(Job.ACTION, words).touch(List.of(of(Job.LABEL, address), hint("to open")), new Touch.Open(address));
    }

    /** A straight line this many pixels wide, rounded down to four. */
    public static Text line(int width, Shade shade) { return new Text(List.of(new Part(" ".repeat(width / 4), Job.HEADING, shade, null, false, true, null))); }

    private static Text hint(String what) { return of(Job.ACTION, "Click " + what + "!"); }
    private static Text one(String words, Job job, Shade shade, Color custom, boolean bold) { return new Text(List.of(new Part(words, job, shade, custom, bold, false, null))); }

    /** Shows these lines when a player points at this text in chat. */
    public Text hover(Text... lines) { return change(p -> p.touch(new Touch(List.of(lines), p.touch == null ? null : p.touch.click()))); }
    /** A click puts this in the chat box, ready to finish or send, such as {@code "/msg Steve "}. */
    public Text suggests(String words) { return click(new Touch.Suggest(words), "to write"); }
    /** A click copies this. */
    public Text copies(String words) { return click(new Touch.Copy(words), "to copy"); }

    private Text click(Touch.Click click, String what) { return change(p -> p.touch(new Touch(p.touch == null || p.touch.hover().isEmpty() ? List.of(hint(what)) : p.touch.hover(), click))); }
    private Text touch(List<Text> hover, Touch.Click click) { return change(p -> p.touch(new Touch(hover, click))); }
    private Text change(UnaryOperator<Part> change) { return new Text(parts.stream().map(change).toList()); }

    public Text plus(Text more) {
        var all = new ArrayList<>(parts);
        all.addAll(more.parts);
        return new Text(all);
    }

    public Text plus(Job job, String words) { return plus(of(job, words)); }

    /** Just the words. */
    public String plain() { return parts.stream().map(Part::words).collect(Collectors.joining()); }

    public boolean has(Job job) { return parts.stream().anyMatch(p -> p.job == job); }
}
