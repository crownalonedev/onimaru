package onimaru.check;

import onimaru.check.Problem.Rule;
import onimaru.hud.Bar;
import onimaru.hud.Sidebar;
import onimaru.menu.Ask;
import onimaru.menu.Look;
import onimaru.menu.Look.Role;
import onimaru.message.Announcement;
import onimaru.message.Title;
import onimaru.text.Color;
import onimaru.text.Job;
import onimaru.text.Text;
import onimaru.text.Theme;
import onimaru.text.Widths;

import java.util.ArrayList;
import java.util.List;

/** Reads a menu the way a careful reviewer would, and lists what breaks the style. */
public final class StyleCheck {
    private static final Color DESCRIPTION = Color.hex("120312"), TITLE_BAR = Color.hex("C6C6C6"), CHAT = Color.hex("303030");
    private static final double READABLE = 3;
    private static final int TITLE_ROOM = 162, LINE_ROOM = 220, CHAT_ROOM = 320, SIDEBAR_ROOM = 150, MOST_LINES = 12;

    private final Look look;
    private final Theme theme;
    private final List<Problem> found = new ArrayList<>();

    private StyleCheck(Look look, Theme theme) { this.look = look; this.theme = theme; }

    public static List<Problem> check(Look look, Theme theme) {
        var check = new StyleCheck(look, theme);
        check.title();
        look.slots().forEach(check::slot);
        check.emptyRows();
        check.navigation();
        return List.copyOf(check.found);
    }

    /** A line in chat. The game breaks it after 320 pixels, and nobody reads a fourth line. */
    public static List<Problem> chat(Text line, Theme theme) { return words(line, theme, CHAT_ROOM * 3, "chat: three lines at most"); }

    public static List<Problem> announcement(Announcement news, Theme theme) {
        var found = new ArrayList<Problem>();
        for (var line : news.lines()) found.addAll(words(line, theme, Announcement.WIDTH, "one line of an announcement"));
        if (news.lines().size() > 9) found.add(new Problem(Rule.LONG_LINE, -1, "This announcement has more than 9 lines and pushes everything else out of chat."));
        return List.copyOf(found);
    }

    /** Sized for a normal screen: 1920 by 1080 with the game's biggest buttons. */
    public static List<Problem> title(Title title, Theme theme) {
        var found = new ArrayList<>(bare(title.words(), theme, 110, "a title. Move some of it to the line under it"));
        if (title.under() != null) found.addAll(bare(title.under(), theme, 220, "the line under a title"));
        return List.copyOf(found);
    }

    public static List<Problem> actionBar(Text line, Theme theme) { return bare(line, theme, 300, "an action bar"); }

    /** It covers the world all the time, so it stays small. */
    public static List<Problem> sidebar(Sidebar sidebar, Theme theme) {
        var lines = sidebar.lines();
        var found = new ArrayList<>(words(sidebar.title(), theme, SIDEBAR_ROOM, "the top of the sidebar"));
        for (var line : lines) found.addAll(boxless(line, theme, SIDEBAR_ROOM, "the sidebar", "the sidebar"));
        if (lines.size() > Sidebar.MOST) found.add(new Problem(Rule.LONG_LINE, -1, "The sidebar has " + lines.size() + " lines, and the game shows only " + Sidebar.MOST + "."));
        for (int i = 0; i < lines.size(); i++) if (blank(lines, i) && (i + 1 == lines.size() || blank(lines, i + 1))) found.add(new Problem(Rule.EMPTY_ROWS, -1, "The sidebar has an empty line too many after line " + i + "."));
        return List.copyOf(found);
    }

    private static boolean blank(List<Text> lines, int line) { return lines.get(line).plain().isBlank(); }

    public static List<Problem> bars(List<Bar> bars, Theme theme) {
        var found = new ArrayList<Problem>();
        for (var bar : bars) found.addAll(bare(bar.words(), theme, 220, "a boss bar"));
        if (bars.size() > 3) found.add(new Problem(Rule.LONG_LINE, -1, "There are " + bars.size() + " boss bars on the screen at once. Three is the most anyone can follow."));
        return List.copyOf(found);
    }

    /** The box to type in. Its words stand on the darkened world. */
    public static List<Problem> box(Ask.Box box, Theme theme) {
        var found = new ArrayList<>(words(box.title(), theme, 250, "the title of a box"));
        if (box.about() != null) found.addAll(words(box.about(), theme, 192 * 3, "the box: three lines at most"));
        if (box.wrong() != null) found.addAll(words(box.wrong(), theme, 192 * 3, "the box: three lines at most"));
        found.addAll(words(box.button(), theme, 140, "a button"));
        return List.copyOf(found);
    }

    /** Titles and action bars have no dark box behind them, so gray words get lost in the world. */
    private static List<Problem> bare(Text line, Theme theme, int room, String where) { return boxless(line, theme, room, where, "titles, action bars and boss bars"); }

    private static List<Problem> boxless(Text line, Theme theme, int room, String where, String places) {
        var found = new ArrayList<>(words(line, theme, room, where));
        for (var part : line.parts()) if (!part.words().isBlank() && (part.job() == Job.LABEL || part.job() == Job.QUIET))
            found.add(new Problem(Rule.HARD_TO_READ, -1, "\"" + part.words().strip() + "\" is gray with the world right behind it. Use Job.VALUE in " + places + "."));
        return found;
    }

    private static List<Problem> words(Text line, Theme theme, int room, String where) {
        var check = new StyleCheck(null, theme);
        check.colors(-1, line, CHAT);
        for (var part : line.parts()) if (part.touch() != null) for (var hover : part.touch().hover()) check.colors(-1, hover, DESCRIPTION);
        if (Widths.of(line) > room) check.add(Rule.LONG_LINE, -1, "\"" + line.plain().strip() + "\" is too long for " + where + ".");
        return List.copyOf(check.found);
    }

    private void title() {
        colors(-1, look.title(), TITLE_BAR);
        if (Widths.of(look.title()) > TITLE_ROOM) add(Rule.LONG_TITLE, -1, "The title \"" + look.title().plain() + "\" is too long for the menu.");
    }

    private void slot(int number, Look.Slot slot) {
        if (slot.lines().size() > MOST_LINES) add(Rule.LONG_LINE, number, "The description of \"" + slot.lines().getFirst().plain() + "\" has " + slot.lines().size() + " lines. Twelve is the most: show the best and \"and 4 more\", or open a second menu.");
        for (var line : slot.lines()) {
            colors(number, line, DESCRIPTION);
            if (Widths.of(line) > LINE_ROOM) add(Rule.LONG_LINE, number, "\"" + line.plain() + "\" is too long for one line.");
            for (var part : line.parts()) if (part.job() == Job.MONEY && part.words().chars().noneMatch(Character::isDigit)) add(Rule.WRONG_JOB, number, "\"" + part.words() + "\" is colored as money but has no amount in it.");
        }
        boolean hint = slot.lines().stream().anyMatch(l -> l.has(Job.ACTION));
        if (!slot.clicks().isEmpty() && !hint) add(Rule.NO_HINT, number, "This button can be clicked but doesn't say what happens.");
        if (slot.clicks().isEmpty() && hint) add(Rule.HINT_WITHOUT_CLICK, number, "This says it can be clicked, but nothing happens.");
    }

    private void colors(int slot, Text line, Color behind) {
        for (var part : line.parts()) {
            if (part.words().isBlank()) continue;
            if (part.job() == Job.CUSTOM) add(Rule.RAW_COLOR, slot, "\"" + part.words() + "\" uses its own color " + part.custom().hex() + " instead of a job.");
            var color = theme.color(part);
            if (color.contrast(behind) < READABLE) add(Rule.HARD_TO_READ, slot, "\"" + part.words() + "\" is hard to read in " + color.hex() + ".");
        }
    }

    private void emptyRows() {
        if (has(Role.PAGE)) return;                 // the last page is as tall as the others
        for (int row = 1; row < look.rows(); row++) if (empty(row) && empty(row - 1)) add(Rule.EMPTY_ROWS, -1, "Rows " + row + " and " + (row + 1) + " are both empty.");
    }

    private boolean empty(int row) {
        for (int slot = row * 9; slot < row * 9 + 9; slot++) {
            var here = look.slots().get(slot);
            if (look.open().contains(slot) || here != null && here.role() != Role.FILLER) return false;
        }
        return true;
    }

    private void navigation() {
        if (look.kind() == Look.Kind.CONFIRM || look.kind() == Look.Kind.PUT) {
            if (!has(Role.CANCEL) || !has(Role.CONFIRM)) add(Rule.NAVIGATION, -1, "This menu needs both cancel and confirm.");
            return;
        }
        if (!has(Role.CLOSE)) add(Rule.NAVIGATION, -1, "There is no close button.");
        if (look.kind() == Look.Kind.LIST && !has(Role.BACK)) add(Rule.NAVIGATION, -1, "There is no way back to the menu before this one.");
    }

    private boolean has(Role role) { return look.slots().values().stream().anyMatch(s -> s.role() == role); }

    private void add(Rule rule, int slot, String message) { found.add(new Problem(rule, slot, message)); }
}
