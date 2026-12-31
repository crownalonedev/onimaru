package onimaru.render;

import com.google.gson.JsonObject;
import onimaru.render.ItemPainter.Face;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Items whose shape is inside the game's program instead of in its files: chests, beds, banners, shields, heads and a few more.
 * The numbers were read from the running game, 1.21.11. Each shape is made of boxes; a box takes its pictures from one spot in the texture, always folded the same way.
 */
final class Specials {
    private static final Map<String, Integer> DYES = Map.ofEntries(Map.entry("white", 0xF9FFFE), Map.entry("orange", 0xF9801D), Map.entry("magenta", 0xC74EBD), Map.entry("light_blue", 0x3AB3DA), Map.entry("yellow", 0xFED83D), Map.entry("lime", 0x80C71F),
        Map.entry("pink", 0xF38BAA), Map.entry("gray", 0x474F52), Map.entry("light_gray", 0x9D9D97), Map.entry("cyan", 0x169C9C), Map.entry("purple", 0x8932B8), Map.entry("blue", 0x3C44AA), Map.entry("brown", 0x835432), Map.entry("green", 0x5E7C16), Map.entry("red", 0xB02E26), Map.entry("black", 0x1D1D21));

    /** Where a part is: turned, made bigger or smaller, then moved. In 16ths of a block. */
    private record Place(double[][] turn, double[] at) {
        static Place at(double x, double y, double z, double sizeX, double sizeY, double sizeZ) { return new Place(new double[][]{{sizeX, 0, 0}, {0, sizeY, 0}, {0, 0, sizeZ}}, new double[]{x, y, z}); }
        double[] of(double... p) { var q = ItemPainter.apply(turn, p); for (int i = 0; i < 3; i++) q[i] += at[i]; return q; }
        Place move(double x, double y, double z) { return new Place(turn, of(x, y, z)); }
        /** In radians, first around x, then y, then z. */
        Place turn(double x, double y, double z) { return new Place(ItemPainter.times(turn, ItemPainter.times(ItemPainter.times(ItemPainter.turnZ(z), ItemPainter.turnY(y)), ItemPainter.turnX(x))), at); }
        Place size(double size) { return new Place(ItemPainter.times(turn, new double[][]{{size, 0, 0}, {0, size, 0}, {0, 0, size}}), at); }
    }

    private final List<Face> out = new ArrayList<>();
    /** The texture in use, how big the game counts it, and whether its back shows too. */
    private String texture;
    private int wide, high, tint = 0xFFFFFF;
    private boolean both;

    private Specials() { }

    /** The sides of one special shape, or null when this isn't one that can be drawn. {@code skin} is the texture for a player's head. */
    static List<Face> of(JsonObject shape, String skin) {
        var s = new Specials();
        return s.draw(shape, skin) ? s.out : null;
    }

    private boolean draw(JsonObject shape, String skin) {
        var home = Place.at(0, 0, 0, 1, 1, 1);
        switch (shape.get("type").getAsString().replace("minecraft:", "")) {
            case "chest" -> {
                paint(inside("entity/chest/", shape), 64, 64, false);
                box(home, 0, 19, 1, 0, 1, 14, 10, 14);
                box(home, 0, 0, 1, 9, 1, 14, 5, 14);
                box(home, 0, 0, 7, 7, 15, 2, 4, 1);
            }
            case "bed" -> {
                paint(inside("entity/bed/", shape), 64, 64, false);
                var head = Place.at(0, 9, 0, 1, 1, 1).turn(Math.PI / 2, 0, 0).move(8, 8, 8).turn(0, 0, Math.PI).move(-8, -8, -8);
                var foot = Place.at(0, 9, -16, 1, 1, 1).turn(Math.PI / 2, 0, 0).move(8, 8, 8).turn(0, 0, Math.PI).move(-8, -8, -8);
                box(head, 0, 0, 0, 0, 0, 16, 16, 6);
                box(head.turn(Math.PI / 2, 0, Math.PI / 2), 50, 6, 0, 6, 0, 3, 3, 3);
                box(head.turn(Math.PI / 2, 0, Math.PI), 50, 18, -16, 6, 0, 3, 3, 3);
                box(foot, 0, 22, 0, 0, 0, 16, 16, 6);
                box(foot.turn(Math.PI / 2, 0, 0), 50, 0, 0, 6, -16, 3, 3, 3);
                box(foot.turn(Math.PI / 2, 0, Math.PI * 1.5), 50, 12, -16, 6, -16, 3, 3, 3);
            }
            case "banner" -> {
                double size = 2 / 3d;
                var pole = Place.at(8, 0, 8, size, -size, -size);
                paint("minecraft:entity/banner_base", 64, 64, false);
                box(pole, 0, 42, -10, -44, -1, 20, 2, 2);
                box(pole, 44, 0, -1, -42, -1, 2, 42, 2);
                var flag = pole.move(0, -44, 0).turn(-.0025 * Math.PI, 0, 0);
                box(flag, 0, 0, -10, 0, -2, 20, 40, 1);
                paint("minecraft:entity/banner/base", 64, 64, false);
                tint = DYES.get(shape.get("color").getAsString());
                box(flag, 0, 0, -10, 0, -2, 20, 40, 1);
            }
            case "shulker_box" -> {
                paint(inside("entity/shulker/", shape), 64, 64, true);
                if (shape.has("openness") && shape.get("openness").getAsDouble() != 0 || shape.has("orientation") && !shape.get("orientation").getAsString().equals("up")) return false;
                var middle = Place.at(8, 23.992, 8, .9995, -.9995, -.9995).move(0, 24, 0);
                box(middle, 0, 0, -8, -16, -8, 16, 12, 16);
                box(middle, 0, 28, -8, -8, -8, 16, 8, 16);
            }
            case "shield" -> {
                var hand = Place.at(0, 0, 0, 1, -1, -1);
                paint("minecraft:entity/shield_base_nopattern", 64, 64, false);
                box(hand, 26, 0, -1, -3, -1, 2, 6, 6);
                box(hand, 0, 0, -6, -11, -2, 12, 22, 1);
            }
            case "conduit" -> {
                paint("minecraft:entity/conduit/base", 32, 16, false);
                box(home.move(8, 8, 8), 0, 0, -3, -3, -3, 6, 6, 6);
            }
            case "decorated_pot" -> {
                paint("minecraft:entity/decorated_pot/decorated_pot_base", 32, 32, false);
                var neck = home.move(0, 37, 16).turn(Math.PI, 0, 0);
                box(neck, 0, 0, 4, 17, 4, 8, 3, 8, -.1, false, "all");
                box(neck, 0, 5, 5, 20, 5, 6, 1, 6, .2, false, "all");
                for (int y : new int[]{16, 0}) box(home.move(1, y, 1), -14, 13, 0, 0, 0, 14, 0, 14, 0, false, "flat");
                paint("minecraft:entity/decorated_pot/decorated_pot_side", 16, 16, false);
                for (var side : List.of(home.move(1, 16, 15).turn(Math.PI, 0, 0), home.move(15, 16, 1).turn(0, 0, Math.PI), home.move(1, 16, 1).turn(0, -Math.PI / 2, Math.PI), home.move(15, 16, 15).turn(0, Math.PI / 2, Math.PI)))
                    box(side, 1, 0, 0, 0, 0, 14, 16, 0, 0, false, "north");
            }
            case "trident" -> {
                var hand = Place.at(0, 0, 0, 1, -1, -1);
                paint("minecraft:entity/trident", 32, 32, false);
                box(hand, 0, 6, -.5, 2, -.5, 1, 25, 1);
                box(hand, 4, 0, -1.5, 0, -.5, 3, 2, 1);
                box(hand, 4, 3, -2.5, -3, -.5, 1, 4, 1);
                box(hand, 0, 0, -.5, -4, -.5, 1, 4, 1);
                box(hand, 4, 3, 1.5, -3, -.5, 1, 4, 1, 0, true, "all");
            }
            case "player_head" -> { paint(skin, 64, 64, true); head(true); }
            case "head" -> {
                if (shape.has("texture") || shape.has("animation") && shape.get("animation").getAsDouble() != 0) return false;
                switch (shape.get("kind").getAsString()) {
                    case "skeleton" -> { paint("minecraft:entity/skeleton/skeleton", 64, 32, true); head(false); }
                    case "wither_skeleton" -> { paint("minecraft:entity/skeleton/wither_skeleton", 64, 32, true); head(false); }
                    case "creeper" -> { paint("minecraft:entity/creeper/creeper", 64, 32, true); head(false); }
                    case "zombie" -> { paint("minecraft:entity/zombie/zombie", 64, 64, true); head(true); }
                    case "piglin" -> {
                        paint("minecraft:entity/piglin/piglin", 64, 64, true);
                        var head = neck();
                        box(head, 0, 0, -5, -8, -4, 10, 8, 8);
                        box(head, 31, 1, -2, -4, -5, 4, 4, 1);
                        box(head, 2, 4, 2, -2, -5, 1, 2, 1);
                        box(head, 2, 0, -3, -2, -5, 1, 2, 1);
                        box(head.move(4.5, -6, 0).turn(0, 0, -.7), 51, 6, 0, 0, -2, 1, 5, 4);
                        box(head.move(-4.5, -6, 0).turn(0, 0, .7), 39, 6, -1, 0, -2, 1, 5, 4);
                    }
                    case "dragon" -> {
                        paint("minecraft:entity/enderdragon/dragon", 256, 256, true);
                        var head = Place.at(8, 0, 8, -1, -1, 1).move(0, -5.99, 0).turn(0, Math.PI, 0).size(.75);
                        box(head, 176, 44, -6, -1, -24, 12, 5, 16);
                        box(head, 112, 30, -8, -8, -10, 16, 16, 16);
                        box(head, 0, 0, -5, -12, -4, 2, 4, 6, 0, true, "all");
                        box(head, 112, 0, -5, -3, -22, 2, 2, 4, 0, true, "all");
                        box(head, 0, 0, 3, -12, -4, 2, 4, 6);
                        box(head, 112, 0, 3, -3, -22, 2, 2, 4);
                        box(head.move(0, 4, -8).turn(.2, 0, 0), 176, 65, -6, 0, -16, 12, 4, 16);
                    }
                    default -> { return false; }
                }
            }
            case "copper_golem_statue" -> {
                if (!shape.get("pose").getAsString().equals("standing")) return false;
                paint(shape.get("texture").getAsString().replaceFirst("textures/", "").replaceFirst("\\.png$", ""), 64, 64, true);
                var body = Place.at(8, 24, 8, -1, -1, 1).turn(0, Math.PI, Math.PI).move(0, -5, 0);
                box(body, 16, 27, 0, 0, -2, 4, 5, 4);
                box(body, 0, 27, -4, 0, -2, 4, 5, 4);
                box(body, 0, 15, -4, -6, -3, 8, 6, 6);
                var head = body.move(0, -6, 0);
                box(head, 0, 0, -4, -5, -5, 8, 5, 10, .015, false, "all");
                box(head, 56, 0, -1, -2, -6, 2, 3, 2);
                box(head, 37, 8, -1, -9, -1, 2, 4, 2, -.015, false, "all");
                box(head, 37, 0, -2, -13, -2, 4, 4, 4, -.015, false, "all");
                box(body.move(-4, -6, 0), 36, 16, -3, -1, -2, 3, 10, 4);
                box(body.move(4, -6, 0), 50, 16, 0, -1, -2, 3, 10, 4);
            }
            default -> { return false; }
        }
        return true;
    }

    private static Place neck() { return Place.at(8, 0, 8, -1, -1, 1).turn(0, Math.PI, 0); }

    private void head(boolean hat) {
        box(neck(), 0, 0, -4, -8, -4, 8, 8, 8);
        if (hat) box(neck(), 32, 0, -4, -8, -4, 8, 8, 8, .25, false, "all");
    }

    private static String inside(String folder, JsonObject shape) {
        var name = shape.get("texture").getAsString();
        int colon = name.indexOf(':');
        return (colon < 0 ? "minecraft" : name.substring(0, colon)) + ":" + folder + name.substring(colon + 1);
    }

    private void paint(String texture, int wide, int high, boolean both) { this.texture = texture; this.wide = wide; this.high = high; this.both = both; }

    private void box(Place place, int u, int v, double x, double y, double z, double w, double h, double d) { box(place, u, v, x, y, z, w, h, d, 0, false, "all"); }

    /** One box. Its pictures start at u, v in the texture: top and bottom next to each other, and the four sides in a row under them. {@code grown} makes it thicker without changing the pictures, {@code mirrored} swaps left and right. */
    private void box(Place place, int u, int v, double x, double y, double z, double w, double h, double d, double grown, boolean mirrored, String sides) {
        double left = x - grown, top = y - grown, near = z - grown, right = x + w + grown, low = y + h + grown, far = z + d + grown;
        if (mirrored) { double was = left; left = right; right = was; }
        double[] a = {left, top, near}, b = {right, top, near}, c = {right, low, near}, e = {left, low, near}, f = {left, top, far}, g = {right, top, far}, i = {right, low, far}, k = {left, low, far};
        double u1 = u + d, u2 = u1 + w, u3 = u2 + w, u4 = u2 + d, u5 = u4 + w, v1 = v + d, v2 = v1 + h;
        if (!sides.equals("north")) {
            side(place, mirrored, u1, v, u2, v1, g, f, a, b);
            side(place, mirrored, u2, v1, u3, v, c, e, k, i);
        }
        if (sides.equals("all")) side(place, mirrored, u, v1, u1, v2, a, f, k, e);
        if (!sides.equals("flat")) side(place, mirrored, u1, v1, u2, v2, b, a, e, c);
        if (!sides.equals("all")) return;
        side(place, mirrored, u2, v1, u4, v2, g, b, c, i);
        side(place, mirrored, u4, v1, u5, v2, f, g, i, k);
    }

    private void side(Place place, boolean mirrored, double u1, double v1, double u2, double v2, double[]... corners) {
        double[][] at = new double[4][], uv = {{u2 / wide, v1 / high}, {u1 / wide, v1 / high}, {u1 / wide, v2 / high}, {u2 / wide, v2 / high}};
        for (int i = 0; i < 4; i++) at[i] = place.of(corners[i]);
        if (mirrored) { var p = at[1]; at[1] = at[3]; at[3] = p; var q = uv[1]; uv[1] = uv[3]; uv[3] = q; }           // or it would be inside out
        out.add(new Face(at, uv, texture, tint, both));
    }
}
