package onimaru.message;

import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;
import onimaru.text.Widths;

import java.util.ArrayList;
import java.util.List;

/** News in chat: a heading and a few centered lines between two straight ones. */
public final class Announcement {
    /** Just inside the game's normal chat, which is 320 wide. */
    public static final int WIDTH = 312;
    private final Shade shade;
    private final List<Text> body = new ArrayList<>();

    private Announcement(String heading, Shade shade) { this.shade = shade; body.add(Text.name(heading, shade)); }

    public static Announcement of(String heading, Shade shade) { return new Announcement(heading, shade); }

    public Announcement line(Text line) { body.add(line); return this; }
    public Announcement line(String line) { return line(Text.of(Job.LABEL, line)); }

    /** Chat buttons and links next to each other, with room above them. */
    public Announcement buttons(Text... buttons) {
        body.add(Text.BLANK);
        var row = buttons[0];
        for (int i = 1; i < buttons.length; i++) row = row.plus(Text.of(Job.LABEL, "   ")).plus(buttons[i]);
        body.add(row);
        return this;
    }

    /** The finished block, one text for each line. */
    public List<Text> lines() {
        var out = new ArrayList<Text>();
        out.add(Text.line(WIDTH, shade));
        for (var line : body) out.add(Text.of(Job.LABEL, " ".repeat(Math.max(0, Math.round((WIDTH - Widths.of(line)) / 8f)))).plus(line));
        out.add(Text.line(WIDTH, shade));
        return List.copyOf(out);
    }
}
