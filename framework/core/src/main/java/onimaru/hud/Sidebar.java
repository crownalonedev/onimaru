package onimaru.hud;

import onimaru.menu.Details;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.ArrayList;
import java.util.List;

/** The box on the right side of the screen, which players know as the scoreboard: a name, and a few lines about the player and the server. */
public record Sidebar(Text title, Shade shade, List<Text> lines, boolean headed) {
    /** The game leaves out everything after this many lines. */
    public static final int MOST = 15;

    public Sidebar { lines = List.copyOf(lines); }

    /** Usually the server's name, such as {@code Sidebar.of("Onimaru", Shade.ORANGE)}. The shade colors the headings and values too. */
    public static Sidebar of(String title, Shade shade) { return new Sidebar(Text.name(title, shade), shade, List.of(), false); }

    /** A part of its own, such as "You" or "Server", with an empty line above it and bullets below. */
    public Sidebar heading(String words) { return heading(words, shade); }
    /** The same with a color of its own, which its values take too. */
    public Sidebar heading(String words, Shade shade) { return new Sidebar(title, shade, with(Text.BLANK, Text.name(words, shade)), true); }

    public Sidebar value(String label, Object value) { return value(label, Text.heading(String.valueOf(value), shade)); }
    /** For a value with its own color, such as a rank: {@code value("Rank", Text.name("Samurai", Shade.RED))}. */
    public Sidebar value(String label, Text value) {
        var start = headed ? Text.heading("• ", shade) : new Text(List.of());
        return line(start.plus(Job.VALUE, label + ": ").plus(value));
    }
    /** An amount of money, in green. */
    public Sidebar money(String label, double amount) { return value(label, Text.of(Job.MONEY, Details.dollars(amount))); }
    /** Something in the player's favor, in green. */
    public Sidebar good(String label, Object value) { return value(label, Text.of(Job.CONFIRM, String.valueOf(value))); }
    /** Something to worry about, in red. */
    public Sidebar bad(String label, Object value) { return value(label, Text.of(Job.DANGER, String.valueOf(value))); }

    /** A line of your own. */
    public Sidebar line(Text line) { return new Sidebar(title, shade, with(line), headed); }
    public Sidebar gap() { return line(Text.BLANK); }
    /** The last line, with an empty one above it: usually the server's address, in the color of the title. */
    public Sidebar foot(String words) { return new Sidebar(title, shade, with(Text.BLANK, Text.heading(words, title.parts().getFirst().shade())), headed); }

    private List<Text> with(Text... more) {
        var all = new ArrayList<>(lines);
        all.addAll(List.of(more));
        return all;
    }
}
