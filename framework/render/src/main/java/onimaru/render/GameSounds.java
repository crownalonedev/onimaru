package onimaru.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The game's sounds, from the launcher's folder on this computer. */
public final class GameSounds {
    private final Path assets;
    private final JsonObject files;
    private JsonObject events;

    private GameSounds(Path assets, JsonObject files) { this.assets = assets; this.files = files; }

    /** Finds them for this version, or gives an empty one when they aren't there. */
    public static GameSounds installed(String version) {
        try {
            var game = GameFiles.folder();
            var id = JsonParser.parseString(Files.readString(game.resolve("versions/" + version + "/" + version + ".json"))).getAsJsonObject().getAsJsonObject("assetIndex").get("id").getAsString();
            return new GameSounds(game.resolve("assets"), JsonParser.parseString(Files.readString(game.resolve("assets/indexes/" + id + ".json"))).getAsJsonObject().getAsJsonObject("objects"));
        } catch (IOException | RuntimeException missing) { return new GameSounds(null, new JsonObject()); }
    }

    public boolean any() { return assets != null; }

    private JsonObject events() {
        if (events == null) events = file("minecraft/sounds.json").map(f -> { try { return JsonParser.parseString(Files.readString(f)).getAsJsonObject(); } catch (IOException e) { throw new UncheckedIOException(e); } }).orElseGet(JsonObject::new);
        return events;
    }

    public Collection<String> names() { return any() ? List.copyOf(events().keySet()) : List.of(); }

    /** One of the recordings of a sound such as {@code block.anvil.land}. */
    public Optional<Path> recording(String name) {
        name = name.replaceFirst("^minecraft:", "");
        for (int i = 0; i < 5 && any() && events().has(name); i++) {
            var one = events().getAsJsonObject(name).getAsJsonArray("sounds").get(0);
            var file = one.isJsonObject() ? one.getAsJsonObject().get("name").getAsString() : one.getAsString();
            if (one.isJsonObject() && one.getAsJsonObject().has("type") && one.getAsJsonObject().get("type").getAsString().equals("event")) { name = file.replaceFirst("^minecraft:", ""); continue; }
            return file("minecraft/sounds/" + file.replaceFirst("^minecraft:", "") + ".ogg");
        }
        return Optional.empty();
    }

    private Optional<Path> file(String name) {
        if (!files.has(name)) return Optional.empty();
        var hash = files.getAsJsonObject(name).get("hash").getAsString();
        return Optional.of(assets.resolve("objects/" + hash.substring(0, 2) + "/" + hash)).filter(Files::isRegularFile);
    }
}
