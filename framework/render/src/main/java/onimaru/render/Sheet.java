package onimaru.render;

import onimaru.text.Text;
import onimaru.text.Theme;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;

/** A picture being drawn, measured in the game's own pixels. */
final class Sheet {
    private static final int BACKGROUND = 0xFF16181C;
    private final GameFiles files;
    private final GameFont font;
    private final Theme theme;
    final BufferedImage image;
    final int scale;
    final Set<String> notes;

    Sheet(GameFiles files, GameFont font, Theme theme, int w, int h, int scale, Set<String> notes) {
        this.files = files;
        this.font = font;
        this.theme = theme;
        this.scale = scale;
        this.notes = notes;
        image = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h * scale; y++) for (int x = 0; x < w * scale; x++) image.setRGB(x, y, BACKGROUND);
    }

    void dot(int x, int y, int rgb) { if (rgb >>> 24 != 0 && x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) image.setRGB(x, y, Pixels.over(image.getRGB(x, y), rgb)); }

    void stamp(BufferedImage from, int px, int py) { for (int y = 0; y < from.getHeight(); y++) for (int x = 0; x < from.getWidth(); x++) dot(px + x, py + y, from.getRGB(x, y)); }

    void copy(BufferedImage from, int sx, int sy, int w, int h, int x, int y) { stretch(from, sx, sy, w, h, x, y, w, h); }

    void stretch(BufferedImage from, int sx, int sy, int sw, int sh, int x, int y, int w, int h) {
        for (int py = 0; py < h * scale; py++) for (int px = 0; px < w * scale; px++) dot(x * scale + px, y * scale + py, from.getRGB(sx + px * sw / (w * scale), sy + py * sh / (h * scale)));
    }

    void fill(int x, int y, int w, int h, int color) { for (int py = 0; py < h * scale; py++) for (int px = 0; px < w * scale; px++) dot(x * scale + px, y * scale + py, color); }

    /** The dark box with the purple edge, with its words starting here. */
    void description(List<Text> lines, int x, int y) {
        int w = lines.stream().mapToInt(font::width).max().orElse(0), h = lines.size() == 1 ? 8 : lines.size() * 10;
        nine("tooltip/background", x - 12, y - 12, w + 24, h + 24, 9, false);
        nine("tooltip/frame", x - 12, y - 12, w + 24, h + 24, 10, true);
        for (int i = 0; i < lines.size(); i++) { text(lines.get(i), x, y, true); y += i == 0 ? 12 : 10; }
    }

    void sprite(String name, int x, int y) { var s = files.texture("minecraft:gui/sprites/" + name).orElseThrow(); copy(s, 0, 0, s.getWidth(), s.getHeight(), x, y); }

    /** The left part of a sprite. */
    void start(String name, int x, int y, int wide) { var s = files.texture("minecraft:gui/sprites/" + name).orElseThrow(); copy(s, 0, 0, wide, s.getHeight(), x, y); }

    /** A box whose corners keep their size, while its middle is stretched or repeated. */
    void nine(String name, int x, int y, int w, int h, int edge, boolean stretch) {
        var s = files.texture("minecraft:gui/sprites/" + name).orElseThrow();
        int n = s.getWidth(), middle = n - edge * 2;
        int[][] across = {{0, edge, 0, edge}, {edge, middle, edge, w - edge * 2}, {n - edge, edge, w - edge, edge}}, down = {{0, edge, 0, edge}, {edge, middle, edge, h - edge * 2}, {n - edge, edge, h - edge, edge}};
        for (var a : across) for (var d : down) {
            if (stretch) { stretch(s, a[0], d[0], a[1], d[1], x + a[2], y + d[2], a[3], d[3]); continue; }
            for (int yy = 0; yy < d[3]; yy += d[1]) for (int xx = 0; xx < a[3]; xx += a[1]) copy(s, a[0], d[0], Math.min(a[1], a[3] - xx), Math.min(d[1], d[3] - yy), x + a[2] + xx, y + d[2] + yy);
        }
    }

    void text(Text text, int x, int y, boolean shadow) { text(text, x * scale, y * scale, scale, shadow); }

    /** Words with their own size, placed in the picture's pixels: {@code size} of those for each pixel of a letter. */
    void text(Text text, int x, int y, int size, boolean shadow) {
        if (shadow) pass(text, x + size, y + size, size, true);
        pass(text, x, y, size, false);
    }

    private void pass(Text text, int x, int y, int size, boolean dim) {
        for (var part : text.parts()) {
            int rgb = theme.color(part).rgb(), from = x;
            if (dim) rgb = rgb >> 2 & 0x3F3F3F;
            rgb = Pixels.lit(rgb);
            for (int c : part.words().codePoints().toArray()) {
                var letter = font.letter(c);
                if (letter == null) {
                    notes.add("The letter " + Character.toString(c) + " isn't in the game's main font, so its box is a stand-in");
                    for (int i = 0; i < 5 * size; i++) for (int j = 0; j < 8 * size; j++) if (i < size || j < size || i >= 4 * size || j >= 7 * size) dot(x + i, y + j, 0xFFF800F8);
                    x += (6 + (part.bold() ? 1 : 0)) * size;
                    continue;
                }
                if (letter.sheet() != null) for (int bold = 0; bold <= (part.bold() ? 1 : 0); bold++) letter(letter, x + bold * size, y - letter.up() * size, size, rgb);
                x += (letter.step() + (part.bold() ? 1 : 0)) * size;
            }
            if (part.struck()) for (int py = 0; py < size; py++) for (int px = from - size; px < x; px++) dot(px, y + size * 7 / 2 + py, 0xFF000000 | rgb);
        }
    }

    private void letter(GameFont.Letter l, int x, int y, int size, int rgb) {
        int w = (int) Math.round(l.w() * l.scale() * size), h = (int) Math.round(l.h() * l.scale() * size);
        for (int py = 0; py < h; py++) for (int px = 0; px < w; px++) {
            int a = l.sheet().getRGB(l.x() + px * l.w() / w, l.y() + py * l.h() / h) >>> 24;
            if (a > 25) dot(x + px, y + py, a << 24 | rgb);
        }
    }
}
