package onimaru.render;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** Skins for heads, from Minecraft's skin server. Each is downloaded once and kept in a folder. */
final class Skins {
    /** {@code mistake} is a skin that doesn't exist, {@code note} is one that can't be had right now. The other two are null. */
    record Skin(BufferedImage image, String mistake, String note) { }

    static final Path FOLDER = Path.of("build/skins");
    static final URI SERVER = URI.create("https://textures.minecraft.net/texture/");
    private static final Pattern ID = Pattern.compile("[0-9a-f]{40,64}");
    /** The skins players without their own have, in the game's order. */
    private static final List<String> USUAL = List.of("alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri");

    private final Path folder;
    private final URI server;
    private final Map<String, Skin> known = new HashMap<>();

    Skins(Path folder, URI server) { this.folder = folder; this.server = server; }

    /** The texture for a head nobody chose a skin for. */
    static String usual() { return "minecraft:entity/player/slim/steve"; }

    /** The texture the game gives this player when it can't find theirs. */
    static String usual(UUID player) { int i = Math.floorMod(player.hashCode(), USUAL.size() * 2); return "minecraft:entity/player/" + (i < USUAL.size() ? "slim/" : "wide/") + USUAL.get(i % USUAL.size()); }

    /** {@code id} is the last part of its address. */
    Skin of(String id) { return known.computeIfAbsent(id, this::find); }

    private Skin find(String id) {
        if (!ID.matcher(id).matches()) return new Skin(null, "\"" + id + "\" isn't the id of a skin", null);       // it becomes a file name and an address
        var file = folder.resolve(id + ".png");
        try {
            if (Files.isRegularFile(file)) { var skin = read(Files.readAllBytes(file)); if (skin != null) return new Skin(skin, null, null); }
            HttpResponse<byte[]> answer;
            try (var web = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) { answer = web.send(HttpRequest.newBuilder(server.resolve(id)).timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofByteArray()); }
            if (answer.statusCode() == 404) return new Skin(null, "There is no skin " + id + " on Minecraft's skin server", null);
            if (answer.statusCode() != 200) return later(id);
            var skin = read(answer.body());
            if (skin == null) return new Skin(null, "What Minecraft's skin server has at " + id + " isn't a skin", null);
            Files.createDirectories(folder);
            var part = Files.createTempFile(folder, id.substring(0, 8), ".part");           // so a test that stops halfway leaves no broken skin
            Files.write(part, answer.body());
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            return new Skin(skin, null, null);
        } catch (IOException noInternet) { return later(id); }
        catch (InterruptedException stopped) { Thread.currentThread().interrupt(); return later(id); }
    }

    private static Skin later(String id) { return new Skin(null, null, "The skin " + id + " couldn't be downloaded, so this head isn't drawn. Try again with internet"); }

    /** Cleans it up the way the game does, or gives null when it isn't a skin. */
    private static BufferedImage read(byte[] file) throws IOException {
        var raw = ImageIO.read(new ByteArrayInputStream(file));
        if (raw == null || raw.getWidth() != 64 || raw.getHeight() != 64 && raw.getHeight() != 32) return null;
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < raw.getHeight(); y++) for (int x = 0; x < 64; x++) image.setRGB(x, y, y < 16 && x < 32 ? raw.getRGB(x, y) | 0xFF000000 : raw.getRGB(x, y));
        if (raw.getHeight() == 64) return image;
        // Old skins couldn't leave the hat out, so one without any see-through part means there is none.
        for (int y = 0; y < 32; y++) for (int x = 32; x < 64; x++) if (image.getRGB(x, y) >>> 24 < 128) return image;
        for (int y = 0; y < 32; y++) for (int x = 32; x < 64; x++) image.setRGB(x, y, 0);
        return image;
    }
}
