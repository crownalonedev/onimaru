package onimaru.render;

import com.google.gson.JsonObject;
import onimaru.text.Text;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** The game's letters. The first list that has a letter wins, as in the game. */
final class GameFont {
    /** {@code up} is how far the letter starts above the usual top of a line. */
    record Letter(BufferedImage sheet, int x, int y, int w, int h, double scale, int up, int step) { }

    private final GameFiles files;
    private final Map<Integer, Letter> letters = new HashMap<>();

    GameFont(GameFiles files) {
        this.files = files;
        load("minecraft:default");
    }

    private void load(String font) {
        var file = files.json("font/", font);
        if (file.isEmpty()) return;
        for (var element : file.get().getAsJsonArray("providers")) {
            var provider = element.getAsJsonObject();
            switch (provider.get("type").getAsString().replace("minecraft:", "")) {
                case "reference" -> load(provider.get("id").getAsString());
                case "space" -> provider.getAsJsonObject("advances").entrySet().forEach(e -> letters.putIfAbsent(e.getKey().codePointAt(0), new Letter(null, 0, 0, 0, 0, 1, 0, e.getValue().getAsInt())));
                case "bitmap" -> bitmap(provider);
                default -> { }      // The last-resort letters aren't in the game's own file, so they are reported when used.
            }
        }
    }

    private void bitmap(JsonObject provider) {
        var name = provider.get("file").getAsString();
        var sheet = files.texture(name.substring(0, name.length() - 4)).orElseThrow();
        var rows = provider.getAsJsonArray("chars");
        int[] first = rows.get(0).getAsString().codePoints().toArray();
        int w = sheet.getWidth() / first.length, h = sheet.getHeight() / rows.size(), height = provider.has("height") ? provider.get("height").getAsInt() : 8, ascent = provider.get("ascent").getAsInt();
        double scale = (double) height / h;
        for (int row = 0; row < rows.size(); row++) {
            int[] chars = rows.get(row).getAsString().codePoints().toArray();
            for (int column = 0; column < chars.length; column++) {
                if (chars[column] == 0) continue;
                int used = 0;
                for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) if (sheet.getRGB(column * w + x, row * h + y) >>> 24 != 0) used = x + 1;
                letters.putIfAbsent(chars[column], new Letter(sheet, column * w, row * h, w, h, scale, ascent - 7, (int) (.5 + used * scale) + 1));
            }
        }
    }

    Letter letter(int character) { return letters.get(character); }

    int width(Text text) {
        return text.parts().stream().mapToInt(p -> p.words().codePoints().map(c -> (letters.containsKey(c) ? letters.get(c).step : 6) + (p.bold() ? 1 : 0)).sum()).sum();
    }
}
