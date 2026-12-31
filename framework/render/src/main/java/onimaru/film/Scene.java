package onimaru.film;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import onimaru.animation.Facing;
import onimaru.animation.Lane;
import onimaru.animation.Point;
import onimaru.animation.Pose;
import onimaru.animation.Shown;
import onimaru.animation.Timeline;
import onimaru.animation.Turn;
import onimaru.render.Shapes;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An animation for the viewer: the same moves a server sends, and what everything looks like. */
final class Scene {
    private final Shapes shapes;
    private final Map<String, Integer> textures = new LinkedHashMap<>();
    private final JsonArray pictures = new JsonArray(), looks = new JsonArray();
    private final Map<Shown, Integer> known = new LinkedHashMap<>();

    private Scene(Shapes shapes) { this.shapes = shapes; }

    static JsonObject of(Timeline timeline, Shapes shapes, Review review) { return new Scene(shapes).write(timeline, review); }

    private JsonObject write(Timeline timeline, Review review) {
        var out = new JsonObject();
        out.addProperty("name", timeline.name());
        out.addProperty("version", shapes.version());
        out.addProperty("length", timeline.length());
        out.addProperty("distance", timeline.distance());
        var lanes = new JsonArray();
        timeline.lanes().forEach(l -> lanes.add(lane(l)));
        out.add("lanes", lanes);
        var bursts = new JsonArray();
        for (var b : timeline.bursts()) {
            var o = new JsonObject();
            o.addProperty("at", b.at());
            o.addProperty("type", b.type());
            o.add("position", point(b.position()));
            o.addProperty("count", b.count());
            o.add("spread", point(b.spread()));
            o.addProperty("speed", b.speed());
            o.addProperty("size", b.size());
            if (b.color() != null) o.addProperty("color", b.color().rgb());
            var sprites = new JsonArray();
            shapes.particle(b.type()).forEach(t -> sprites.add(texture(t)));
            o.add("sprites", sprites);
            bursts.add(o);
        }
        out.add("bursts", bursts);
        var noises = new JsonArray();
        for (var n : timeline.noises()) { var o = new JsonObject(); o.addProperty("at", n.at()); o.addProperty("type", n.type()); o.addProperty("volume", n.volume()); o.addProperty("pitch", n.pitch()); noises.add(o); }
        out.add("noises", noises);
        var beats = new JsonArray();
        for (var b : timeline.beats()) { var o = new JsonObject(); o.addProperty("at", b.at()); o.addProperty("name", b.name()); beats.add(o); }
        out.add("beats", beats);
        out.add("looks", looks);
        out.add("textures", pictures);
        out.add("frame", frame(timeline));
        for (var part : Map.of("fix", review.fix(), "look", review.look(), "facts", review.facts(), "notes", review.notes()).entrySet()) { var a = new JsonArray(); part.getValue().forEach(a::add); out.add(part.getKey(), a); }
        return out;
    }

    private JsonObject lane(Lane lane) {
        var o = new JsonObject();
        o.addProperty("name", lane.name());
        o.addProperty("block", lane.block());
        o.addProperty("text", lane.text());
        o.addProperty("facing", lane.facing().name());
        o.addProperty("from", lane.from());
        o.addProperty("until", lane.until());
        o.add("first", pose(lane.first()));
        var moves = new JsonArray();
        for (var m : lane.moves()) { var j = new JsonObject(); j.addProperty("at", m.at()); j.addProperty("ticks", m.ticks()); j.add("to", pose(m.to())); moves.add(j); }
        o.add("moves", moves);
        var shows = new JsonArray();
        for (var s : lane.shows()) { var j = new JsonObject(); j.addProperty("at", s.at()); j.addProperty("look", s.shown() == null ? -1 : look(s.shown())); shows.add(j); }
        o.add("shows", shows);
        var keys = new JsonArray();
        lane.keys().stream().filter(k -> k >= lane.from()).forEach(keys::add);
        o.add("keys", keys);
        return o;
    }

    private int look(Shown shown) {
        return known.computeIfAbsent(shown, s -> {
            var shape = shapes.of(s);
            var o = new JsonObject();
            o.add("least", point(shape.least()));
            o.add("most", point(shape.most()));
            if (shape.words() != null) o.addProperty("words", add(shape.words()));
            // For the graphics card: every corner in one list, and one list for each texture.
            var byTexture = new LinkedHashMap<String, List<Shapes.Side>>();
            for (var side : shape.sides()) byTexture.computeIfAbsent(side.texture(), k -> new ArrayList<>()).add(side);
            var parts = new JsonArray();
            byTexture.forEach((name, sides) -> {
                var part = new JsonObject();
                part.addProperty("texture", texture(name));
                JsonArray at = new JsonArray(), uv = new JsonArray(), tint = new JsonArray();
                for (var side : sides) {
                    for (int i = 0; i < 4; i++) { add(at, side.corners()[i].x(), side.corners()[i].y(), side.corners()[i].z()); add(uv, side.uv()[i][0], side.uv()[i][1]); }
                    tint.add(side.tint());
                }
                part.add("at", at);
                part.add("uv", uv);
                part.add("tint", tint);
                parts.add(part);
            });
            o.add("parts", parts);
            looks.add(o);
            return looks.size() - 1;
        });
    }

    private int texture(String name) { return textures.computeIfAbsent(name, n -> add(shapes.texture(n))); }

    private int add(BufferedImage image) {
        try (var bytes = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", bytes);
            pictures.add("data:image/png;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray()));
            return pictures.size() - 1;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private static void add(JsonArray to, double... numbers) { for (double n : numbers) to.add(new JsonPrimitive(Math.round(n * 1e5) / 1e5)); }
    private static JsonArray point(Point p) { var a = new JsonArray(); add(a, p.x(), p.y(), p.z()); return a; }

    /** Its middle, its turn, its size, and the corner blocks hang from. */
    private static JsonArray pose(Pose pose) {
        var a = new JsonArray();
        for (double n : new double[]{pose.at().x(), pose.at().y(), pose.at().z(), pose.turn().x(), pose.turn().y(), pose.turn().z(), pose.turn().w(), pose.size().x(), pose.size().y(), pose.size().z()}) a.add(new JsonPrimitive(Math.round(n * 1e7) / 1e7));
        return a;
    }

    /** The room it needs, so every picture of it has the same size and place. */
    private JsonArray frame(Timeline timeline) {
        double[] a = {-.6, 0, -.6}, b = {.6, 1.2, .6};
        for (var lane : timeline.lanes()) for (int t = lane.from(); t < lane.until(); t++) {
            if (lane.shown(t) == null) continue;
            var shape = shapes.of(lane.shown(t));
            var turns = lane.facing() == Facing.FIXED ? List.of(lane.played(t).turn()) : List.of(lane.played(t).turn(), Turn.degrees(0, 90, 0).then(lane.played(t).turn()));
            for (var turn : turns) { var box = Box.of(shape, lane.played(t), turn); for (int i = 0; i < 8; i++) grow(a, b, box.corner(i)); }
        }
        for (var burst : timeline.bursts()) { grow(a, b, burst.position().plus(burst.spread())); grow(a, b, burst.position().minus(burst.spread())); }
        var out = new JsonArray();
        add(out, a);
        add(out, b);
        return out;
    }

    private static void grow(double[] a, double[] b, Point p) {
        double[] n = {p.x(), p.y(), p.z()};
        for (int i = 0; i < 3; i++) { a[i] = Math.min(a[i], n[i]); b[i] = Math.max(b[i], n[i]); }
    }
}
