package onimaru.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import onimaru.animation.Point;
import onimaru.animation.Shown;
import onimaru.animation.Turn;
import onimaru.render.ItemPainter.Face;
import onimaru.text.Text;
import onimaru.text.Theme;
import onimaru.text.Words;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** What displays look like in the world, from the game on this computer. */
public final class Shapes {
    /** Sides in blocks around the middle, or a picture of words. {@code least} and {@code most} are the corners of the smallest box around it, which leans by {@code lean}. {@code points} are the places where it has a corner. {@code mistake} is something that doesn't exist, or null. */
    public record Shape(List<Side> sides, List<Point> points, BufferedImage words, Point least, Point most, Turn lean, String mistake, List<String> notes) { }
    public record Side(Point[] corners, double[][] uv, String texture, int tint) { }

    /** How big a pixel of a letter is in the world. */
    public static final double LETTER = .025;
    /** What a block is like when nobody says so. The first of its values that's in here is used. */
    private static final Set<String> USUAL = Set.of("axis=y", "facing=north", "half=bottom", "half=lower", "type=bottom", "type=single", "shape=straight", "shape=north_south", "face=wall", "part=foot", "hinge=left", "open=false", "lit=false", "powered=false", "snowy=false",
        "waterlogged=false", "north=false", "south=false", "east=false", "west=false", "up=false", "down=false", "north=none", "south=none", "east=none", "west=none", "extended=false", "triggered=false", "attached=false", "hanging=false", "eye=false", "has_book=false",
        "enabled=true", "conditional=false", "inverted=false", "occupied=false", "in_wall=false", "bottom=false", "attachment=floor", "thickness=tip", "vertical_direction=up", "tilt=none", "leaves=none", "orientation=north_up", "mode=load", "sculk_sensor_phase=inactive", "vault_state=active", "trial_spawner_state=active", "creaking_heart_state=uprooted");
    private static final int GRASS = 0x7CBD6B, LEAVES = 0x48B518;

    private final GameFiles files;
    private final ItemPainter items;
    private final GameFont font;
    private final Theme theme;
    private final Map<Shown, Shape> done = new HashMap<>();

    public Shapes(GameFiles files, Theme theme) { this.files = files; this.theme = theme; items = new ItemPainter(files); font = new GameFont(files); }

    public Shape of(Shown shown) { return done.computeIfAbsent(shown, s -> switch (s) {
        case Shown.Item item -> item(item);
        case Shown.Block block -> block(block.name());
        case Shown.Words words -> words(words.lines());
    }); }

    private Shape item(Shown.Item item) {
        var notes = new ArrayList<String>();
        var drawn = items.draw(item.icon(), 1);
        var faces = items.faces(item.icon(), notes);
        if (item.icon().glint()) notes.add("The enchanted shine isn't shown");
        return shape(faces, drawn.mistake() == null ? null : drawn.mistake() + ".", notes);
    }

    private Shape shape(List<Face> faces, String mistake, List<String> notes) {
        var sides = new ArrayList<Side>();
        for (var face : faces) {
            var corners = new Point[4];
            for (int i = 0; i < 4; i++) { var c = face.corners()[i]; corners[i] = new Point(c[0] / 16 - .5, c[1] / 16 - .5, c[2] / 16 - .5); }
            sides.add(new Side(corners, face.uv(), face.texture(), face.tint()));
        }
        var told = List.copyOf(new LinkedHashSet<>(notes));
        if (sides.isEmpty()) return new Shape(List.of(), corners(new Point(-.5, -.5, -.5), new Point(.5, .5, .5)), null, new Point(-.5, -.5, -.5), new Point(.5, .5, .5), Turn.NONE, mistake, told);
        // The front and back of a flat item are mostly empty, so only its edges count. A sword is long and thin, but diagonal.
        boolean flat = faces.size() > 6 && faces.stream().skip(2).anyMatch(Shapes::edge);
        var points = sides.stream().filter(s -> !flat || edge(s.uv)).flatMap(s -> Stream.of(s.corners)).distinct().toList();
        Shape best = null;
        double least = Double.MAX_VALUE;
        for (int angle : flat ? new int[]{0, 45} : new int[]{0}) {
            var lean = Turn.degrees(0, 0, angle);
            var back = Turn.degrees(0, 0, -angle);
            double[] a = {1e9, 1e9, 1e9}, b = {-1e9, -1e9, -1e9};
            for (var point : points) { var p = back.of(point); double[] n = {p.x(), p.y(), p.z()}; for (int k = 0; k < 3; k++) { a[k] = Math.min(a[k], n[k]); b[k] = Math.max(b[k], n[k]); } }
            double area = (b[0] - a[0]) * (b[1] - a[1]);
            if (area < least * .9) { least = area; best = new Shape(sides, points, null, new Point(a[0], a[1], a[2]), new Point(b[0], b[1], b[2]), lean, mistake, told); }
        }
        return best;
    }

    private static List<Point> corners(Point a, Point b) { var out = new ArrayList<Point>(); for (int i = 0; i < 8; i++) out.add(new Point((i & 1) == 0 ? a.x() : b.x(), (i & 2) == 0 ? a.y() : b.y(), (i & 4) == 0 ? a.z() : b.z())); return List.copyOf(out); }

    /** The edge of a flat item has the color of a single pixel. */
    private static boolean edge(Face face) { return edge(face.uv()); }
    private static boolean edge(double[][] uv) { return uv[0][0] == uv[2][0] && uv[0][1] == uv[2][1]; }

    /* ---------- blocks ---------- */
    private Shape block(String written) {
        var notes = new ArrayList<String>();
        int bracket = written.indexOf('[');
        String name = bracket < 0 ? written : written.substring(0, bracket), plain = name.replace("minecraft:", "");
        var file = files.json("blockstates/", name);
        if (file.isEmpty()) {
            var closest = Words.closest(plain, files.items().stream().map(i -> i.replace("minecraft:", "")).toList());
            return shape(List.of(), "Minecraft " + files.version() + " has no block called " + plain + "." + (closest == null ? "" : " Did you mean " + closest + "?"), notes);
        }
        var state = new LinkedHashMap<String, String>();
        if (bracket >= 0) for (var part : written.substring(bracket + 1, written.length() - 1).split(",")) state.put(part.substring(0, part.indexOf('=')), part.substring(part.indexOf('=') + 1));
        var faces = new ArrayList<Face>();
        for (var model : models(file.get(), state)) {
            var tints = new JsonArray();
            if (plain.equals("grass_block") || plain.contains("fern") || plain.endsWith("_grass")) tints.add(tint(GRASS));
            else if (plain.endsWith("leaves") || plain.equals("vine")) tints.add(tint(plain.startsWith("birch") ? 0x80A755 : plain.startsWith("spruce") ? 0x619961 : LEAVES));
            for (var face : items.faces(new ItemPainter.Part(model.get("model").getAsString(), tints), Looks.Custom.PLAIN, plain, notes)) faces.add(turned(face, model.has("x") ? model.get("x").getAsInt() : 0, model.has("y") ? model.get("y").getAsInt() : 0));
        }
        if (faces.isEmpty()) notes.add("The block " + plain + " has a special shape that can't be drawn yet");
        return shape(faces, null, notes);
    }

    private static JsonObject tint(int color) { var o = new JsonObject(); o.addProperty("type", "constant"); o.addProperty("value", color); return o; }

    /** The models of a block in this state. */
    private static List<JsonObject> models(JsonObject file, Map<String, String> state) {
        var out = new ArrayList<JsonObject>();
        if (file.has("multipart")) {
            for (var part : file.getAsJsonArray("multipart")) if (!part.getAsJsonObject().has("when") || fits(part.getAsJsonObject().getAsJsonObject("when"), state)) out.add(first(part.getAsJsonObject().get("apply")));
            return out;
        }
        JsonElement best = null;
        int most = -1;
        for (var variant : file.getAsJsonObject("variants").entrySet()) {
            int score = 0;
            for (var part : variant.getKey().split(",")) {
                int is = part.indexOf('=');
                if (is < 0) continue;
                var wanted = state.get(part.substring(0, is));
                if (wanted == null) score += USUAL.contains(part) ? 1 : 0; else score += wanted.equals(part.substring(is + 1)) ? 100 : -100;
            }
            if (score > most) { most = score; best = variant.getValue(); }
        }
        if (best != null) out.add(first(best));
        return out;
    }

    private static JsonObject first(JsonElement one) { return one.isJsonArray() ? one.getAsJsonArray().get(0).getAsJsonObject() : one.getAsJsonObject(); }

    private static boolean fits(JsonObject when, Map<String, String> state) {
        if (when.has("OR")) { for (var one : when.getAsJsonArray("OR")) if (fits(one.getAsJsonObject(), state)) return true; return false; }
        if (when.has("AND")) { for (var one : when.getAsJsonArray("AND")) if (!fits(one.getAsJsonObject(), state)) return false; return true; }
        for (var part : when.entrySet()) {
            boolean any = false;
            for (var value : part.getValue().getAsString().split("\\|")) any |= state.containsKey(part.getKey()) ? state.get(part.getKey()).equals(value) : USUAL.contains(part.getKey() + "=" + value);
            if (!any) return false;
        }
        return true;
    }

    /** Blocks are turned clockwise, in quarters. */
    private static Face turned(Face face, int x, int y) {
        if (x == 0 && y == 0) return face;
        var corners = new double[4][];
        for (int i = 0; i < 4; i++) {
            double px = face.corners()[i][0] - 8, py = face.corners()[i][1] - 8, pz = face.corners()[i][2] - 8;
            for (int n = 0; n < x / 90; n++) { double was = py; py = pz; pz = -was; }
            for (int n = 0; n < y / 90; n++) { double was = px; px = -pz; pz = was; }
            corners[i] = new double[]{px + 8, py + 8, pz + 8};
        }
        return new Face(corners, face.uv(), face.texture(), face.tint(), face.both());
    }

    /* ---------- words ---------- */
    /** The game puts the bottom middle of the words at the spot. */
    private Shape words(List<Text> lines) {
        var notes = new LinkedHashSet<String>();
        int wide = lines.stream().mapToInt(font::width).max().orElse(0), high = lines.size() * 10 - 1;
        var sheet = new Sheet(files, font, theme, wide + 1, high + 1, 1, notes);
        for (int y = 0; y < sheet.image.getHeight(); y++) for (int x = 0; x < sheet.image.getWidth(); x++) sheet.image.setRGB(x, y, 0);
        for (int i = 0; i < lines.size(); i++) sheet.text(lines.get(i), (int) (wide / 2d - font.width(lines.get(i)) / 2d + 1), i * 10 + 1, true);
        Point least = new Point(-wide / 2d * LETTER, 0, 0), most = new Point((wide / 2d + 1) * LETTER, (high + 1) * LETTER, 0);
        return new Shape(List.of(), corners(least, most), sheet.image, least, most, Turn.NONE, null, List.copyOf(notes));
    }

    /* ---------- the rest ---------- */
    public BufferedImage texture(String name) { return files.texture(name).orElseThrow(); }

    /** The pictures particles go through, or none when there are no such particles. */
    public List<String> particle(String type) {
        var file = files.json("particles/", type);
        if (file.isEmpty()) return List.of();
        var out = new ArrayList<String>();
        if (file.get().has("textures")) for (var t : file.get().getAsJsonArray("textures")) { var name = t.getAsString(); int colon = name.indexOf(':'); out.add((colon < 0 ? "minecraft" : name.substring(0, colon)) + ":particle/" + name.substring(colon + 1)); }
        out.removeIf(t -> files.texture(t).isEmpty());
        return out;
    }

    public String version() { return files.version(); }
}
