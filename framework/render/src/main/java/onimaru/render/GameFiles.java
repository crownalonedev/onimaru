package onimaru.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipFile;

/** Minecraft's own pictures and models, read from the copy already on this computer. Nothing is copied out of it. */
public final class GameFiles implements AutoCloseable {
    private final ZipFile zip;
    private final String version;
    private Looks looks = new Looks();
    private Skins skins = new Skins(Skins.FOLDER, Skins.SERVER);
    private final Map<String, Optional<BufferedImage>> images = new HashMap<>();
    private final Map<String, Optional<JsonObject>> data = new HashMap<>();

    private GameFiles(ZipFile zip, String version) { this.zip = zip; this.version = version; }

    /** Finds this version in the normal Minecraft folder. */
    public static GameFiles installed(String version) { return open(folder().resolve("versions/" + version + "/" + version + ".jar"), version); }

    /** Where the launcher keeps the game. */
    static Path folder() {
        String home = System.getProperty("user.home"), os = System.getProperty("os.name").toLowerCase();
        return os.contains("win") ? Path.of(Optional.ofNullable(System.getenv("APPDATA")).orElse(home), ".minecraft")
            : os.contains("mac") ? Path.of(home, "Library/Application Support/minecraft") : Path.of(home, ".minecraft");
    }

    public static GameFiles open(Path jar, String version) {
        if (!Files.isRegularFile(jar)) throw new IllegalStateException("Minecraft " + version + " isn't installed here. Open the Minecraft launcher, run " + version + " once, then try again. Looked for " + jar);
        try { return new GameFiles(new ZipFile(jar.toFile()), version); } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public String version() { return version; }

    /** Adds the items and textures of Nexo, ItemsAdder and Oraxen, from the folder where a test server saved them. */
    public GameFiles textures(Path folder) {
        try { for (var pack : looks.packs) pack.close(); } catch (IOException e) { throw new UncheckedIOException(e); }
        looks = Looks.in(folder, format());
        images.clear();
        data.clear();
        return this;
    }

    Looks looks() { return looks; }

    /** Keeps downloaded skins in this folder instead of {@code build/skins}. */
    public GameFiles skins(Path folder) { return skins(folder, Skins.SERVER); }
    GameFiles skins(Path folder, URI server) { skins = new Skins(folder, server); images.clear(); return this; }
    Skins skins() { return skins; }

    /** The game's number for the resource packs it reads. */
    private int format() {
        try (var in = new InputStreamReader(zip.getInputStream(zip.getEntry("version.json")), StandardCharsets.UTF_8)) {
            var number = JsonParser.parseReader(in).getAsJsonObject().get("pack_version");
            return !number.isJsonObject() ? number.getAsInt() : number.getAsJsonObject().get(number.getAsJsonObject().has("resource_major") ? "resource_major" : "resource").getAsInt();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    /** A picture such as {@code minecraft:item/diamond}, or {@code skin:} and the id of a skin. Moving textures give their first frame. */
    Optional<BufferedImage> texture(String name) {
        if (name.startsWith("skin:")) return Optional.ofNullable(skins.of(name.substring(5)).image());
        return images.computeIfAbsent(name, n -> read("textures/", n, ".png").flatMap(in -> {
            try (in) {
                var raw = ImageIO.read(in);
                if (raw == null) return Optional.empty();              // a pack can have a file there that isn't a picture
                int height = has("textures/", n, ".png.mcmeta") && raw.getHeight() > raw.getWidth() ? raw.getWidth() : raw.getHeight();
                var image = new BufferedImage(raw.getWidth(), height, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < height; y++) for (int x = 0; x < raw.getWidth(); x++) image.setRGB(x, y, stored(raw, x, y));
                return Optional.of(image);
            } catch (IOException broken) { return Optional.empty(); }
        }));
    }

    /** Java brightens gray pictures when asked for their colors, so those are read as they were saved. */
    private static int stored(BufferedImage image, int x, int y) {
        var colors = image.getColorModel();
        if (colors instanceof IndexColorModel || colors.getColorSpace().getType() != ColorSpace.TYPE_GRAY) return image.getRGB(x, y);
        var dots = image.getRaster();
        int gray = dots.getSample(x, y, 0) * 255 / ((1 << dots.getSampleModel().getSampleSize(0)) - 1);
        return (dots.getNumBands() > 1 ? dots.getSample(x, y, 1) * 255 / ((1 << dots.getSampleModel().getSampleSize(1)) - 1) : 255) << 24 | gray * 0x010101;
    }

    /** A data file, such as {@code json("models/", "minecraft:item/diamond")}. */
    Optional<JsonObject> json(String folder, String name) {
        return data.computeIfAbsent(folder + name, k -> read(folder, name, ".json").flatMap(in -> {
            try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) { return Optional.of(JsonParser.parseReader(reader).getAsJsonObject()); } catch (IOException | RuntimeException broken) { return Optional.empty(); }
        }));
    }

    /** Every item the game has. */
    List<String> items() {
        String folder = "assets/minecraft/items/";
        return zip.stream().map(e -> e.getName()).filter(n -> n.startsWith(folder) && n.endsWith(".json")).map(n -> "minecraft:" + n.substring(folder.length(), n.length() - 5)).sorted().toList();
    }

    private boolean has(String folder, String name, String ending) {
        var found = read(folder, name, ending);
        try { if (found.isPresent()) found.get().close(); } catch (IOException e) { throw new UncheckedIOException(e); }
        return found.isPresent();
    }

    private Optional<java.io.InputStream> read(String folder, String name, String ending) {
        try {
            // Fonts stay the game's own: packs put pictures between the letters there.
            if (!folder.equals("font/")) for (var pack : looks.packs) {
                try { var found = pack.open(path(folder, name, ending)); if (found != null) return Optional.of(found); } catch (IOException protectedFile) { looks.unreadable(pack); }
            }
            var entry = zip.getEntry(path(folder, name, ending));
            return entry == null ? Optional.empty() : Optional.of(zip.getInputStream(entry));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private static String path(String folder, String name, String ending) {
        int colon = name.indexOf(':');
        return "assets/" + (colon < 0 ? "minecraft" : name.substring(0, colon)) + "/" + folder + name.substring(colon + 1) + ending;
    }

    @Override public void close() throws IOException { for (var pack : looks.packs) pack.close(); zip.close(); }
}
