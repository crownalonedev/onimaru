package onimaru.render;

import onimaru.hud.Bar;
import onimaru.hud.Sidebar;
import onimaru.menu.Ask;
import onimaru.text.Color;
import onimaru.text.Job;
import onimaru.text.Text;
import onimaru.text.Theme;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Draws chat, titles, action bars, boss bars and the sidebar where the game puts them, on a 1920 by 1080 screen with the biggest buttons. That is where words run out of room first. */
public final class HudPainter {
    private static final int WIDTH = 480, HEIGHT = 270, CHAT = 320, LINE = 9;
    private static final int SKY = 0xFF8FB6FF, GRASS = 0xFF6A9448, BEHIND_CHAT = 0x80000000, SYSTEM = 0xFFD0D0D0;

    private final GameFiles files;
    private final GameFont font;
    private final Theme theme;

    public HudPainter(GameFiles files, Theme theme) { this.files = files; this.theme = theme; font = new GameFont(files); }

    /** With {@code pointedAt} chat is open, and the mouse is on the newest words with that in them. It may be null. */
    public Picture paint(Hud hud, String pointedAt, int scale) { return paint(hud, pointedAt, null, List.of(), scale); }

    /** Chat open with an unfinished command, and the words offered for its end. */
    public Picture typing(Hud hud, String line, List<String> offered, int scale) { return paint(hud, null, line, offered, scale); }

    /** The box to type in, over the darkened world. */
    public Picture asking(Ask.Box box, int scale) {
        var notes = new LinkedHashSet<String>();
        var sheet = new Sheet(files, font, theme, WIDTH, HEIGHT, scale, notes);
        world(sheet);
        for (int y = 0; y < HEIGHT; y += 16) for (int x = 0; x < WIDTH; x += 16) sheet.copy(files.texture("minecraft:gui/inworld_menu_background").orElseThrow(), 0, 0, 16, 16, x, y);
        int title = font.width(box.title()), left = (WIDTH - title - 30) / 2;
        sheet.text(box.title(), left, 12, true);
        sheet.sprite("dialog/warning_button", left + title + 10, 6);

        var above = new ArrayList<List<Text>>();
        for (var words : new Text[]{box.about(), box.wrong()}) if (words != null) above.add(wrap(words, 192, ""));
        int high = 33 + above.stream().mapToInt(l -> l.size() * LINE + 18).sum(), y = Math.min(63, HEIGHT - 33 - high), field = WIDTH / 2 - 100;
        for (var lines : above) {
            for (int i = 0; i < lines.size(); i++) sheet.text(lines.get(i), WIDTH / 2 - font.width(lines.get(i)) / 2, y + 4 + i * LINE, true);
            y += lines.size() * LINE + 18;
        }
        sheet.text(box.label(), field, y, true);
        sheet.sprite("widget/text_field", field, y + 13);
        sheet.text(Text.custom(box.start(), new Color(0xE0E0E0)), field + 4, y + 19, true);
        button(sheet, box.button(), WIDTH / 2 - 154);
        button(sheet, box.cancel(), WIDTH / 2 + 4);
        unchecked(notes);
        return new Picture(sheet.image, List.of(), List.copyOf(notes));
    }

    private void button(Sheet sheet, Text words, int x) {
        var sprite = files.texture("minecraft:gui/sprites/widget/button").orElseThrow();
        sheet.copy(sprite, 0, 0, 147, 20, x, HEIGHT - 27);
        sheet.copy(sprite, 197, 0, 3, 20, x + 147, HEIGHT - 27);
        sheet.text(words, x + 75 - font.width(words) / 2, HEIGHT - 21, true);
    }

    private static void world(Sheet sheet) {
        sheet.fill(0, 0, WIDTH, HEIGHT, SKY);
        sheet.fill(0, HEIGHT * 11 / 20, WIDTH, HEIGHT, GRASS);
    }

    /** Versions whose messages, sidebar, bars and text boxes were compared with real screenshots. */
    private static final Set<String> CHECKED = Set.of();

    private void unchecked(Set<String> notes) { if (!CHECKED.contains(files.version())) notes.add("Pictures for Minecraft " + files.version() + " are not verified against the real game yet"); }

    private Picture paint(Hud hud, String pointedAt, String line, List<String> offered, int scale) {
        var notes = new LinkedHashSet<String>();
        var sheet = new Sheet(files, font, theme, WIDTH, HEIGHT, scale, notes);
        world(sheet);
        hotbar(sheet);
        bars(sheet, hud.bars());
        if (hud.sidebar() != null) sidebar(sheet, hud.sidebar());
        if (hud.actionBar() != null) sheet.text(hud.actionBar(), WIDTH / 2 - font.width(hud.actionBar()) / 2, HEIGHT - 72, true);
        if (hud.title() != null) {
            big(sheet, hud.title().words(), 4, -10, scale);
            if (hud.title().under() != null) big(sheet, hud.title().under(), 2, 5, scale);
        }

        var lines = hud.chat().stream().flatMap(t -> wrap(t).stream()).toList();
        int most = pointedAt == null && line == null ? 10 : 20, bottom = HEIGHT - 40;
        lines = lines.subList(Math.max(0, lines.size() - most), lines.size());
        Text.Part pointed = null;
        int mouseX = 0, mouseY = 0;
        for (int i = 0; i < lines.size(); i++) {
            int y = bottom - (lines.size() - i) * LINE, x = 4;
            sheet.fill(0, y, CHAT + 12, LINE, BEHIND_CHAT);
            sheet.fill(0, y, 2, LINE, SYSTEM);
            sheet.text(lines.get(i), x, y + 1, true);
            for (var part : lines.get(i).parts()) {
                int wide = font.width(new Text(List.of(part)));
                if (pointedAt != null && part.touch() != null && part.words().contains(pointedAt)) { pointed = part; mouseX = x + wide / 2; mouseY = y + LINE / 2; }
                x += wide;
            }
        }
        if (pointedAt != null) {
            if (pointed == null) throw new AssertionError("Nothing in chat says \"" + pointedAt + "\" and does something when pointed at.");
            box(sheet, Text.custom("_", new Color(0xE0E0E0)));
            hover(sheet, pointed.touch().hover(), mouseX, mouseY);
        }
        if (line != null) typing(sheet, line, offered);
        unchecked(notes);
        return new Picture(sheet.image, List.of(), List.copyOf(notes));
    }

    private static void box(Sheet sheet, Text typed) {
        sheet.fill(2, HEIGHT - 14, WIDTH - 4, 12, BEHIND_CHAT);
        sheet.text(typed, 4, HEIGHT - 12, true);
    }

    /** The name is gray and the rest aqua, as the game colors one long argument. The first offered word is already filled in. */
    private void typing(Sheet sheet, String line, List<String> offered) {
        int space = line.indexOf(' '), word = line.lastIndexOf(' ') + 1;
        var gray = new Color(0xAAAAAA);
        var typed = space < 0 ? Text.custom(line, gray) : Text.custom(line.substring(0, space), gray).plus(Text.custom(line.substring(space), new Color(0x55FFFF)));
        var start = line.substring(word);
        boolean fills = !offered.isEmpty() && offered.getFirst().startsWith(start);
        box(sheet, typed.plus(Text.custom(fills ? offered.getFirst().substring(start.length()) : "_", new Color(0x808080))));
        if (offered.isEmpty()) return;
        var shown = offered.subList(0, Math.min(10, offered.size()));
        int x = 4 + font.width(Text.of(Job.LABEL, line.substring(0, word))), y = HEIGHT - 15 - shown.size() * 12;
        int wide = shown.stream().mapToInt(w -> font.width(Text.of(Job.LABEL, w))).max().orElse(0);
        sheet.fill(x - 1, y, wide + 1, shown.size() * 12, 0xD0000000);
        for (int i = 0; i < shown.size(); i++) sheet.text(Text.custom(shown.get(i), i == 0 ? new Color(0xFFFF00) : gray), x, y + 2 + i * 12, true);
    }

    private void hover(Sheet sheet, List<Text> lines, int mouseX, int mouseY) {
        if (lines.isEmpty()) return;
        int w = lines.stream().mapToInt(font::width).max().orElse(0), h = lines.size() == 1 ? 8 : lines.size() * 10, x = mouseX + 12, y = mouseY - 12;
        if (x + w > WIDTH) x = Math.max(x - 24 - w, 4);
        if (y + h + 3 > HEIGHT) y = HEIGHT - h - 3;
        sheet.description(lines, x, y);
    }

    /** Titles are drawn from the middle of the screen, in letters this many times bigger. */
    private void big(Sheet sheet, Text words, int times, int down, int scale) {
        sheet.text(words, (WIDTH / 2 - font.width(words) / 2 * times) * scale, (HEIGHT / 2 + down * times) * scale, times * scale, true);
    }

    /** As many as fit in the top third of the screen, as the game does. */
    private void bars(Sheet sheet, List<Bar> bars) {
        int left = WIDTH / 2 - 91, y = 12;
        for (var bar : bars) {
            int filled = (int) (bar.fill() * 181) + (bar.fill() > 0 ? 1 : 0);
            part(sheet, bar, "background", left, y, 182);
            part(sheet, bar, "progress", left, y, filled);
            sheet.text(bar.words(), WIDTH / 2 - font.width(bar.words()) / 2, y - 9, true);
            y += 19;
            if (y >= HEIGHT / 3) return;
        }
    }

    private void part(Sheet sheet, Bar bar, String part, int x, int y, int wide) {
        sheet.start("boss_bar/" + bar.tint().name().toLowerCase(Locale.ROOT) + "_" + part, x, y, wide);
        if (bar.parts() > 1) sheet.start("boss_bar/notched_" + bar.parts() + "_" + part, x, y, wide);
    }

    private void sidebar(Sheet sheet, Sidebar sidebar) {
        var lines = sidebar.lines().subList(0, Math.min(Sidebar.MOST, sidebar.lines().size()));
        int title = font.width(sidebar.title()), wide = Math.max(title, lines.stream().mapToInt(font::width).max().orElse(0));
        int left = WIDTH - wide - 3, bottom = HEIGHT / 2 + lines.size() * LINE / 3, top = bottom - lines.size() * LINE;
        sheet.fill(left - 2, top - LINE - 1, wide + 4, LINE, 0x66000000);
        sheet.fill(left - 2, top - 1, wide + 4, bottom - top + 1, 0x4C000000);
        sheet.text(sidebar.title(), left + wide / 2 - title / 2, top - LINE, false);
        for (int i = 0; i < lines.size(); i++) sheet.text(lines.get(i), left, top + i * LINE, false);
    }

    private static void hotbar(Sheet sheet) {
        int left = WIDTH / 2 - 91;
        sheet.sprite("hud/hotbar", left, HEIGHT - 22);
        sheet.sprite("hud/hotbar_selection", left - 1, HEIGHT - 23);
        sheet.sprite("hud/experience_bar_background", left, HEIGHT - 29);
        for (int i = 0; i < 10; i++) {
            sheet.sprite("hud/heart/container", left + i * 8, HEIGHT - 39);
            sheet.sprite("hud/heart/full", left + i * 8, HEIGHT - 39);
            sheet.sprite("hud/food_empty", left + 173 - i * 8, HEIGHT - 39);
            sheet.sprite("hud/food_full", left + 173 - i * 8, HEIGHT - 39);
        }
    }

    /** Breaks a line where the game does: at the last space that fits. Every line after the first starts with a space. */
    List<Text> wrap(Text line) { return wrap(line, CHAT, " "); }

    private List<Text> wrap(Text line, int most, String indent) {
        var out = new ArrayList<Text>();
        var rest = line;
        while (font.width(rest) > most) {
            var words = rest.plain();
            int end = 0, wide = 0, space = -1, at = 0;
            loop:
            for (var part : rest.parts()) for (int c : part.words().codePoints().toArray()) {
                wide += font.width(new Text(List.of(copy(part, Character.toString(c)))));
                if (wide > most) break loop;
                if (c == ' ') space = at;
                at += Character.charCount(c);
                end = at;
            }
            boolean atSpace = space > 0 && !words.substring(0, space).isBlank();
            out.add(cut(rest, 0, atSpace ? space : end));
            rest = Text.of(Job.LABEL, indent).plus(cut(rest, atSpace ? space + 1 : end, words.length()));
        }
        out.add(rest);
        return out;
    }

    private static Text cut(Text line, int from, int to) {
        var parts = new ArrayList<Text.Part>();
        int at = 0;
        for (var part : line.parts()) {
            int a = Math.max(from - at, 0), b = Math.min(to - at, part.words().length());
            if (a < b) parts.add(copy(part, part.words().substring(a, b)));
            at += part.words().length();
        }
        return new Text(parts);
    }

    private static Text.Part copy(Text.Part p, String words) { return new Text.Part(words, p.job(), p.shade(), p.custom(), p.bold(), p.struck(), p.touch()); }
}
