package onimaru.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import onimaru.menu.Icon;
import onimaru.text.Words;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Draws one item the way the game shows it in a slot, from the game's own description of that item. */
final class ItemPainter {
    /** {@code mistake} is an item that doesn't exist, or null. {@code notes} says what couldn't be drawn. */
    record Drawn(BufferedImage image, String mistake, List<String> notes) { }
    /** {@code special} is a shape from {@link Specials}. The model then only says how it's held. */
    record Part(String model, JsonArray tints, JsonObject special) { Part(String model, JsonArray tints) { this(model, tints, null); } }
    /** A model with everything it takes from the ones it's based on. Without {@code boxes} it's a flat picture. */
    private record Model(Map<String, String> textures, JsonArray boxes, JsonObject gui, String light) { }
    /** One side of a model, in 16ths of a block. The corners go around it, starting at the top left of its texture. {@code both} shows it from behind too. */
    record Face(double[][] corners, double[][] uv, String texture, int tint, boolean both) { Face(double[][] corners, double[][] uv, String texture, int tint) { this(corners, uv, texture, tint, false); } }

    private static final Set<String> ALWAYS_SHINY = Set.of("enchanted_book", "enchanted_golden_apple", "experience_bottle", "nether_star", "written_book", "end_crystal", "debug_stick");
    private static final double[][] BLOCK_LIGHT, FLAT_LIGHT;
    static {
        double[][] lamps = {unit(.2, 1, -.7), unit(-.2, 1, .7)};
        var tilt = times(turnY(-Math.PI / 8), turnX(3 * Math.PI / 4));
        var block = times(times(turnY(1.0821041), turnX(3.2375858)), tilt);
        BLOCK_LIGHT = new double[][]{apply(block, lamps[0]), apply(block, lamps[1])};
        FLAT_LIGHT = new double[][]{apply(tilt, lamps[0]), apply(tilt, lamps[1])};
        for (var light : FLAT_LIGHT) light[1] = -light[1];
    }

    private final GameFiles files;
    private final Map<String, Drawn> done = new HashMap<>();

    ItemPainter(GameFiles files) { this.files = files; }

    /** The item at {@code 16 * scale} pixels. */
    Drawn draw(Icon icon, int scale) { return done.computeIfAbsent(icon.id() + "@" + scale + icon.glint(), k -> paint(icon, scale)); }

    private Drawn paint(Icon icon, int scale) {
        var notes = new ArrayList<String>();
        String mistake = null;
        var canvas = new Canvas(16 * scale);
        boolean ours = icon.source().equals("minecraft") || icon.isHead();
        var look = look(icon);
        var definition = look == null ? Optional.<JsonObject>empty() : files.json("items/", look.model() == null ? icon.id() : look.model());
        var skin = look == null || look.skin() == null || !look.skin().startsWith("skin:") ? null : files.skins().of(look.skin().substring(5));
        if (icon.source().equals("player")) notes.add("A player's own skin only shows in the game. The picture has one of the game's usual ones");
        if (skin != null && skin.image() == null) { mistake = skin.mistake(); if (skin.note() != null) notes.add(skin.note()); }
        else if (ours && definition.isEmpty()) mistake = "Minecraft " + files.version() + " has no item called " + icon.name();
        else if (!ours && !files.looks().knows(icon.source())) notes.add(icon.id() + " can't be drawn until the test server has run once with the plugin that has it (./gradlew runServer), so its look gets saved");
        else if (look == null) {
            var closest = Words.closest(icon.name(), files.looks().names(icon.source()));
            mistake = "There was no " + icon.id() + " on the test server." + (closest == null ? "" : " Did you mean " + icon.source() + ":" + closest + "?") + " If it's new, start the test server again";
        }
        else if (definition.isEmpty()) { var why = files.looks().problems.get(icon.source()); notes.add(icon.id() + " can't be drawn: " + (why != null ? why : "the resource pack has no item called " + look.model())); }
        else {
            var item = icon.isHead() ? "player_head" : icon.name();
            var parts = resolve(definition.get().getAsJsonObject("model"), "gui", look, item, notes);
            for (var part : parts) model(canvas, part, look, item, notes);
            // Nexo has such items for menus with buttons painted on their background.
            if (!ours && parts.isEmpty() && notes.isEmpty()) { notes.add(icon.id() + " is invisible on purpose, so its slot looks empty"); return new Drawn(canvas.image, null, List.copyOf(notes)); }
        }
        if (icon.glint() || look != null && look.shiny() || icon.source().equals("minecraft") && ALWAYS_SHINY.contains(icon.name())) { files.texture("minecraft:misc/enchanted_glint_item").ifPresent(canvas::shine); notes.add("The enchanted shine moves in the game; the picture shows it standing still"); }
        if (canvas.untouched()) { canvas.missing(); if (notes.isEmpty() && mistake == null) notes.add(icon.name() + " has no picture"); }
        return new Drawn(canvas.image, mistake, List.copyOf(notes));
    }

    /** Null when it isn't known. */
    private Looks.Custom look(Icon icon) {
        return switch (icon.source()) {
            case "minecraft" -> Looks.Custom.PLAIN;
            case "head" -> Looks.Custom.head("skin:" + icon.name());
            case "player" -> Looks.Custom.head(Skins.usual(UUID.fromString(icon.name())));
            default -> files.looks().of(icon.id());
        };
    }

    /** The sides of an item in the world, or none when there's nothing to draw. */
    List<Face> faces(Icon icon, List<String> notes) {
        var look = look(icon);
        var definition = look == null ? Optional.<JsonObject>empty() : files.json("items/", look.model() == null ? icon.id() : look.model());
        if (definition.isEmpty() || look.skin() != null && files.texture(look.skin()).isEmpty()) {
            var drawn = draw(icon, 1);
            if (drawn.mistake() != null) notes.add(drawn.mistake() + ".");
            notes.addAll(drawn.notes());
            return List.of();
        }
        var out = new ArrayList<Face>();
        for (var part : resolve(definition.get().getAsJsonObject("model"), "none", look, icon.name(), notes)) out.addAll(faces(part, look, icon.name(), notes));
        return out;
    }

    /** The sides of one model. A flat picture gets the thickness it has in the hand. */
    List<Face> faces(Part part, Looks.Custom look, String item, List<String> notes) {
        var out = new ArrayList<Face>();
        var model = read(part.model, item, notes);
        if (model == null) return out;
        if (part.special != null) {
            var special = Specials.of(part.special, look.skin() == null ? Skins.usual() : look.skin());
            if (special == null) { notes.add(item + " has a special shape that can't be drawn yet"); return out; }
            for (var name : special.stream().map(Face::texture).distinct().toList()) if (files.texture(name).isEmpty()) notes.add(item + ": the picture " + name + " is missing");
            special.stream().filter(f -> files.texture(f.texture).isPresent()).forEach(out::add);
            return out;
        }
        if (model.boxes == null) {
            for (int i = 0; model.textures.containsKey("layer" + i); i++) {
                var name = named(model.textures, "layer" + i);
                var picture = find(model.textures, "layer" + i, item, notes);
                if (picture != null) thick(name, picture, tint(part.tints, i, look, item, notes), out);
            }
            return out;
        }
        for (var element : model.boxes) {
            var box = element.getAsJsonObject();
            double[] from = triple(box, "from", 0), to = triple(box, "to", 0);
            for (var face : box.getAsJsonObject("faces").entrySet()) {
                var side = face.getValue().getAsJsonObject();
                var texture = side.get("texture").getAsString();
                if (find(model.textures, texture, item, notes) == null) continue;
                var corners = corners(face.getKey(), from, to);
                for (int i = 0; i < 4; i++) corners[i] = spin(corners[i], box);
                out.add(new Face(corners, uv(face.getKey(), side, from, to), named(model.textures, texture), side.has("tintindex") ? tint(part.tints, side.get("tintindex").getAsInt(), look, item, notes) : 0xFFFFFF));
            }
        }
        return out;
    }

    private static void thick(String name, BufferedImage picture, int tint, List<Face> out) {
        int w = picture.getWidth(), h = picture.getHeight();
        double front = 8.5, back = 7.5;
        out.add(new Face(new double[][]{{0, 16, front}, {0, 0, front}, {16, 0, front}, {16, 16, front}}, new double[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}, name, tint));
        out.add(new Face(new double[][]{{16, 16, back}, {16, 0, back}, {0, 0, back}, {0, 16, back}}, new double[][]{{1, 0}, {1, 1}, {0, 1}, {0, 0}}, name, tint));
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (clear(picture, x, y)) continue;
            double l = 16d * x / w, r = 16d * (x + 1) / w, t = 16 - 16d * y / h, b = 16 - 16d * (y + 1) / h, u = (x + .5) / w, v = (y + .5) / h;
            var dot = new double[][]{{u, v}, {u, v}, {u, v}, {u, v}};
            if (clear(picture, x - 1, y)) out.add(new Face(new double[][]{{l, t, back}, {l, b, back}, {l, b, front}, {l, t, front}}, dot, name, tint));
            if (clear(picture, x + 1, y)) out.add(new Face(new double[][]{{r, t, front}, {r, b, front}, {r, b, back}, {r, t, back}}, dot, name, tint));
            if (clear(picture, x, y - 1)) out.add(new Face(new double[][]{{l, t, back}, {l, t, front}, {r, t, front}, {r, t, back}}, dot, name, tint));
            if (clear(picture, x, y + 1)) out.add(new Face(new double[][]{{l, b, front}, {l, b, back}, {r, b, back}, {r, b, front}}, dot, name, tint));
        }
    }

    private static boolean clear(BufferedImage picture, int x, int y) { return x < 0 || y < 0 || x >= picture.getWidth() || y >= picture.getHeight() || picture.getRGB(x, y) >>> 24 < 26; }

    /** Some items look different in some situations. This picks how a plain one looks in this one: {@code gui} is a menu, {@code none} is a display in the world. */
    private List<Part> resolve(JsonObject model, String where, Looks.Custom look, String item, List<String> notes) {
        return switch (model.get("type").getAsString().replace("minecraft:", "")) {
            case "model" -> List.of(new Part(model.get("model").getAsString(), model.has("tints") ? model.getAsJsonArray("tints") : new JsonArray()));
            case "composite" -> {
                var all = new ArrayList<Part>();
                for (var m : model.getAsJsonArray("models")) all.addAll(resolve(m.getAsJsonObject(), where, look, item, notes));
                yield all;
            }
            case "condition" -> {
                boolean yes = switch (model.get("property").getAsString().replace("minecraft:", "")) {
                    case "custom_model_data" -> index(model) < look.flags().size() && look.flags().get(index(model));
                    case "has_component" -> look.has().contains(full(model.get("component").getAsString()));
                    default -> false;
                };
                yield resolve(model.getAsJsonObject(yes ? "on_true" : "on_false"), where, look, item, notes);
            }
            case "select" -> {
                if (model.get("property").getAsString().endsWith("display_context")) for (var c : model.getAsJsonArray("cases")) if (lists(c.getAsJsonObject().get("when"), where)) yield resolve(c.getAsJsonObject().getAsJsonObject("model"), where, look, item, notes);
                if (model.get("property").getAsString().endsWith("custom_model_data") && index(model) < look.strings().size()) for (var c : model.getAsJsonArray("cases")) if (lists(c.getAsJsonObject().get("when"), look.strings().get(index(model)))) yield resolve(c.getAsJsonObject().getAsJsonObject("model"), where, look, item, notes);
                yield resolve(model.has("fallback") ? model.getAsJsonObject("fallback") : model.getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model"), where, look, item, notes);
            }
            case "range_dispatch" -> {
                JsonObject best = null;
                if (model.get("property").getAsString().endsWith("custom_model_data") && index(model) < look.floats().size()) {
                    double value = look.floats().get(index(model)) * (model.has("scale") ? model.get("scale").getAsDouble() : 1), highest = Double.NEGATIVE_INFINITY;
                    for (var e : model.getAsJsonArray("entries")) { double from = e.getAsJsonObject().get("threshold").getAsDouble(); if (from <= value && from >= highest) { highest = from; best = e.getAsJsonObject().getAsJsonObject("model"); } }
                }
                yield resolve(best != null ? best : model.has("fallback") ? model.getAsJsonObject("fallback") : model.getAsJsonArray("entries").get(0).getAsJsonObject().getAsJsonObject("model"), where, look, item, notes);
            }
            case "special" -> List.of(new Part(model.get("base").getAsString(), new JsonArray(), model.getAsJsonObject("model")));
            case "empty", "bundle/selected_item" -> List.of();
            default -> { notes.add(item + " has a special shape that can't be drawn yet"); yield List.of(); }
        };
    }

    private static int index(JsonObject model) { return model.has("index") ? model.get("index").getAsInt() : 0; }
    private static String full(String name) { return name.contains(":") ? name : "minecraft:" + name; }

    private static boolean lists(JsonElement when, String word) {
        if (!when.isJsonArray()) return when.getAsString().equals(word);
        for (var e : when.getAsJsonArray()) if (e.getAsString().equals(word)) return true;
        return false;
    }

    /** Puts a model together from the ones it's based on, or null when one is missing. */
    private Model read(String name, String item, List<String> notes) {
        var textures = new HashMap<String, String>();
        JsonArray boxes = null;
        JsonObject gui = null;
        String light = null;
        while (name != null && !name.replace("minecraft:", "").startsWith("builtin/")) {
            var file = files.json("models/", name);
            if (file.isEmpty()) { notes.add(item + ": the model " + name + " is missing"); return null; }
            var m = file.get();
            if (m.has("textures")) m.getAsJsonObject("textures").entrySet().forEach(e -> textures.putIfAbsent(e.getKey(), sprite(e.getValue())));
            if (boxes == null && m.has("elements")) boxes = m.getAsJsonArray("elements");
            if (gui == null && m.has("display") && m.getAsJsonObject("display").has("gui")) gui = m.getAsJsonObject("display").getAsJsonObject("gui");
            if (light == null && m.has("gui_light")) light = m.get("gui_light").getAsString();
            name = m.has("parent") ? m.get("parent").getAsString() : null;
        }
        return new Model(textures, boxes, gui, light);
    }

    private void model(Canvas canvas, Part part, Looks.Custom look, String item, List<String> notes) {
        var model = read(part.model, item, notes);
        if (model == null) return;
        var textures = model.textures;
        if (model.boxes == null && part.special == null) {
            for (int i = 0; textures.containsKey("layer" + i); i++) {
                var texture = find(textures, "layer" + i, item, notes);
                if (texture != null) canvas.flat(texture, tint(part.tints, i, look, item, notes));
            }
            return;
        }
        double[] turn = triple(model.gui, "rotation", 0), move = triple(model.gui, "translation", 0), size = triple(model.gui, "scale", 1);
        var view = times(times(turnX(Math.toRadians(turn[0])), turnY(Math.toRadians(turn[1]))), turnZ(Math.toRadians(turn[2])));
        var lamps = "front".equals(model.light) ? FLAT_LIGHT : BLOCK_LIGHT;
        for (var face : faces(part, look, item, notes)) {
            var corners = new double[4][];
            for (int i = 0; i < 4; i++) {
                var p = new double[3];
                for (int a = 0; a < 3; a++) p[a] = (face.corners[i][a] / 16 - .5) * size[a];
                p = apply(view, p);
                for (int a = 0; a < 3; a++) p[a] += Math.max(-80, Math.min(80, move[a])) / 16;
                corners[i] = p;
            }
            var normal = unit(cross(minus(corners[1], corners[0]), minus(corners[2], corners[0])));
            double bright = Math.min(1, .4 + .6 * (Math.max(0, dot(normal, lamps[0])) + Math.max(0, dot(normal, lamps[1]))));
            canvas.quad(corners, face.uv, files.texture(face.texture).orElseThrow(), face.tint, bright, face.both);
        }
    }

    private static String sprite(JsonElement e) { return e.isJsonObject() ? e.getAsJsonObject().get("sprite").getAsString() : e.getAsString(); }

    /** Follows names like #side to a real texture. */
    private static String named(Map<String, String> textures, String name) {
        for (int i = 0; i < 20 && (name.startsWith("#") || textures.containsKey(name)); i++) name = textures.getOrDefault(name.startsWith("#") ? name.substring(1) : name, "missing");
        return name;
    }

    private BufferedImage find(Map<String, String> textures, String name, String item, List<String> notes) {
        name = named(textures, name);
        var texture = files.texture(name);
        if (texture.isEmpty()) notes.add(item + ": the picture " + name + " is missing");
        return texture.orElse(null);
    }

    private int tint(JsonArray tints, int index, Looks.Custom look, String item, List<String> notes) {
        if (index < 0 || index >= tints.size()) return 0xFFFFFF;
        var tint = tints.get(index).getAsJsonObject();
        var type = tint.get("type").getAsString().replace("minecraft:", "");
        if (type.equals("grass")) {
            double heat = tint.get("temperature").getAsDouble(), rain = tint.get("downfall").getAsDouble() * heat;
            return files.texture("minecraft:colormap/grass").orElseThrow().getRGB((int) ((1 - heat) * 255), (int) ((1 - rain) * 255)) & 0xFFFFFF;
        }
        if (type.equals("dye") && look.dye() != null) return look.dye() & 0xFFFFFF;
        if (type.equals("custom_model_data") && index(tint) < look.colors().size()) return look.colors().get(index(tint)) & 0xFFFFFF;
        var color = tint.has("value") ? tint.get("value") : tint.get("default");
        if (color == null) { notes.add(item + ": its color " + type + " can't be worked out yet"); return 0xFFFFFF; }
        if (!color.isJsonArray()) return color.getAsInt() & 0xFFFFFF;
        int rgb = 0;
        for (var c : color.getAsJsonArray()) rgb = rgb << 8 | (int) Math.round(c.getAsDouble() * 255);
        return rgb;
    }

    /* ---------- boxes ---------- */
    private static double[][] corners(String face, double[] a, double[] b) {
        double x = a[0], y = a[1], z = a[2], X = b[0], Y = b[1], Z = b[2];
        return switch (face) {
            case "down" -> new double[][]{{x, y, Z}, {x, y, z}, {X, y, z}, {X, y, Z}};
            case "up" -> new double[][]{{x, Y, z}, {x, Y, Z}, {X, Y, Z}, {X, Y, z}};
            case "north" -> new double[][]{{X, Y, z}, {X, y, z}, {x, y, z}, {x, Y, z}};
            case "south" -> new double[][]{{x, Y, Z}, {x, y, Z}, {X, y, Z}, {X, Y, Z}};
            case "west" -> new double[][]{{x, Y, z}, {x, y, z}, {x, y, Z}, {x, Y, Z}};
            default -> new double[][]{{X, Y, Z}, {X, y, Z}, {X, y, z}, {X, Y, z}};
        };
    }

    private static double[][] uv(String face, JsonObject side, double[] a, double[] b) {
        double[] r;
        if (side.has("uv")) { r = new double[4]; for (int i = 0; i < 4; i++) r[i] = side.getAsJsonArray("uv").get(i).getAsDouble(); }
        else r = switch (face) {
            case "down" -> new double[]{a[0], 16 - b[2], b[0], 16 - a[2]};
            case "up" -> new double[]{a[0], a[2], b[0], b[2]};
            case "north" -> new double[]{16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]};
            case "south" -> new double[]{a[0], 16 - b[1], b[0], 16 - a[1]};
            case "west" -> new double[]{a[2], 16 - b[1], b[2], 16 - a[1]};
            default -> new double[]{16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]};
        };
        int turned = side.has("rotation") ? side.get("rotation").getAsInt() / 90 : 0;
        var out = new double[4][];
        for (int i = 0; i < 4; i++) { int k = (i + turned) % 4; out[i] = new double[]{(k < 2 ? r[0] : r[2]) / 16, (k == 0 || k == 3 ? r[1] : r[3]) / 16}; }
        return out;
    }

    /** Turns a corner of a box that sits at an angle. */
    private static double[] spin(double[] p, JsonObject box) {
        if (!box.has("rotation")) return p.clone();
        var r = box.getAsJsonObject("rotation");
        var o = triple(r, "origin", 8);
        double[][] m;
        double angle = r.has("angle") ? Math.toRadians(r.get("angle").getAsDouble()) : 0;
        int axis = -1;
        if (r.has("axis")) { axis = "xyz".indexOf(r.get("axis").getAsString()); m = axis == 0 ? turnX(angle) : axis == 1 ? turnY(angle) : turnZ(angle); }
        else m = times(times(turnZ(Math.toRadians(number(r, "z"))), turnY(Math.toRadians(number(r, "y")))), turnX(Math.toRadians(number(r, "x"))));
        var q = apply(m, minus(p, o));
        boolean stretch = axis >= 0 && r.has("rescale") && r.get("rescale").getAsBoolean();
        for (int a = 0; a < 3; a++) q[a] = q[a] * (stretch && a != axis ? 1 / Math.cos(angle) : 1) + o[a];
        return q;
    }

    private static double number(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsDouble() : 0; }

    private static double[] triple(JsonObject o, String key, double otherwise) {
        if (o == null || !o.has(key)) return new double[]{otherwise, otherwise, otherwise};
        var a = o.getAsJsonArray(key);
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    /* ---------- small 3D maths ---------- */
    static double[][] turnX(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[][]{{1, 0, 0}, {0, c, -s}, {0, s, c}}; }
    static double[][] turnY(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[][]{{c, 0, s}, {0, 1, 0}, {-s, 0, c}}; }
    static double[][] turnZ(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[][]{{c, -s, 0}, {s, c, 0}, {0, 0, 1}}; }
    static double[][] times(double[][] a, double[][] b) { var m = new double[3][3]; for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) m[i][j] += a[i][k] * b[k][j]; return m; }
    static double[] apply(double[][] m, double[] v) { return new double[]{dot(m[0], v), dot(m[1], v), dot(m[2], v)}; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] minus(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    private static double[] unit(double... v) { double l = Math.sqrt(dot(v, v)); return l == 0 ? v : new double[]{v[0] / l, v[1] / l, v[2] / l}; }

    /** One square picture with depth, so nearer sides cover farther ones. */
    private static final class Canvas {
        final BufferedImage image;
        final int size;
        final double[] depth;

        Canvas(int size) { this.size = size; image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB); depth = new double[size * size]; java.util.Arrays.fill(depth, -1e9); }

        boolean untouched() {
            for (int rgb : image.getRGB(0, 0, size, size, null, 0, size)) if (rgb != 0) return false;
            return true;
        }

        /** The game's own purple and black squares for something that isn't there. */
        void missing() { for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) image.setRGB(x, y, x * 2 / size == y * 2 / size ? 0xFFF800F8 : 0xFF000000); }

        /** Adds light in the shape of the game's shine. A still guess at something that moves. */
        void shine(BufferedImage light) {
            int n = light.getWidth();
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int rgb = image.getRGB(x, y), glow = light.getRGB(Math.floorMod((x * 2 + y / 2) * 24 / size + 20, n), Math.floorMod((y * 2 - x / 2) * 24 / size + 20, n));
                if (rgb >>> 24 == 0) continue;
                int out = rgb & 0xFF000000;
                for (int shift : new int[]{16, 8, 0}) { double g = (glow >> shift & 255) * .75; out |= (int) Math.min(255, (rgb >> shift & 255) + g * g / 255) << shift; }
                image.setRGB(x, y, out);
            }
        }

        void flat(BufferedImage texture, int tint) {
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) paint(x, y, texture.getRGB(x * texture.getWidth() / size, y * texture.getHeight() / size), tint, 1);
        }

        void quad(double[][] p, double[][] uv, BufferedImage texture, int tint, double bright, boolean both) {
            var s = new double[4][];
            for (int i = 0; i < 4; i++) s[i] = new double[]{(p[i][0] + .5) * size, (.5 - p[i][1]) * size, p[i][2]};
            double ax = s[1][0] - s[0][0], ay = s[1][1] - s[0][1], bx = s[3][0] - s[0][0], by = s[3][1] - s[0][1], area = ax * by - ay * bx;
            if (both ? Math.abs(area) < 1e-6 : area > -1e-6) return;        // facing away, or edge-on
            int x0 = (int) Math.max(0, Math.floor(least(s, 0))), x1 = (int) Math.min(size - 1, Math.ceil(most(s, 0))), y0 = (int) Math.max(0, Math.floor(least(s, 1))), y1 = (int) Math.min(size - 1, Math.ceil(most(s, 1)));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                double dx = x + .5 - s[0][0], dy = y + .5 - s[0][1], a = (dx * by - dy * bx) / area, b = (ax * dy - ay * dx) / area;
                if (a < 0 || a >= 1 || b < 0 || b >= 1) continue;
                double z = s[0][2] + a * (s[1][2] - s[0][2]) + b * (s[3][2] - s[0][2]);
                if (z < depth[y * size + x] - 1e-7) continue;
                double u = uv[0][0] + a * (uv[1][0] - uv[0][0]) + b * (uv[3][0] - uv[0][0]), v = uv[0][1] + a * (uv[1][1] - uv[0][1]) + b * (uv[3][1] - uv[0][1]);
                int rgb = texture.getRGB(Math.clamp((int) Math.floor(u * texture.getWidth()), 0, texture.getWidth() - 1), Math.clamp((int) Math.floor(v * texture.getHeight()), 0, texture.getHeight() - 1));
                if (rgb >>> 24 < 26) continue;
                paint(x, y, rgb, tint, bright);
                depth[y * size + x] = z;
            }
        }

        private static double least(double[][] s, int k) { return Math.min(Math.min(s[0][k], s[1][k]), Math.min(s[2][k], s[3][k])); }
        private static double most(double[][] s, int k) { return Math.max(Math.max(s[0][k], s[1][k]), Math.max(s[2][k], s[3][k])); }

        private void paint(int x, int y, int rgb, int tint, double bright) {
            if (rgb >>> 24 == 0) return;
            int out = rgb & 0xFF000000;
            for (int shift : new int[]{16, 8, 0}) out |= (int) Math.round((rgb >> shift & 255) * (tint >> shift & 255) / 255d * bright * Pixels.LIGHT) << shift;
            image.setRGB(x, y, Pixels.over(image.getRGB(x, y), out));
        }
    }

    /** Items that can't be drawn yet, for tests and reports. */
    Set<String> unsupported() {
        var out = new java.util.TreeSet<String>();
        for (var id : files.items()) if (!draw(Icon.of(id), 1).notes().isEmpty()) out.add(id);
        return out;
    }
}
