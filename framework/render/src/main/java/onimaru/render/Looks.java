package onimaru.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** How items from Nexo, ItemsAdder and Oraxen look, as a server for making plugins saved it. */
final class Looks {
    /** {@code model} is the game's description it uses, and {@code skin} the texture when that is a player's head. The lists are what that description can ask about. */
    record Custom(String item, String model, List<Double> floats, List<Boolean> flags, List<String> strings, List<Integer> colors, Integer dye, boolean shiny, List<String> has, String skin) {
        /** What an item of the game itself looks like. */
        static final Custom PLAIN = new Custom(null, null, List.of(), List.of(), List.of(), List.of(), null, false, List.of(), null);
        /** A head with this texture. */
        static Custom head(String skin) { return new Custom("minecraft:player_head", "minecraft:player_head", List.of(), List.of(), List.of(), List.of(), null, false, List.of(), skin); }
    }

    private final Map<String, Custom> items = new HashMap<>();
    /** The plugins that saved their items, such as {@code nexo}. */
    private final TreeSet<String> sources = new TreeSet<>();
    /** Resource packs that can be read, and why others can't. */
    final List<Pack> packs = new ArrayList<>();
    final Map<String, String> problems = new HashMap<>();

    /** Reads every file in the folder. Nothing there is fine too. */
    static Looks in(Path folder, int format) {
        var out = new Looks();
        if (!Files.isDirectory(folder)) return out;
        try (var files = Files.list(folder)) {
            for (var file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) out.add(file.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(file)).getAsJsonObject(), format);
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return out;
    }

    private void add(String source, JsonObject saved, int format) {
        sources.add(source);
        for (var item : saved.getAsJsonObject("items").entrySet()) {
            var o = item.getValue().getAsJsonObject();
            items.put(item.getKey(), new Custom(o.get("item").getAsString(), o.has("model") ? o.get("model").getAsString() : o.get("item").getAsString(), list(o, "floats").asList().stream().map(e -> e.getAsDouble()).toList(),
                list(o, "flags").asList().stream().map(e -> e.getAsBoolean()).toList(), list(o, "strings").asList().stream().map(e -> e.getAsString()).toList(), list(o, "colors").asList().stream().map(e -> e.getAsInt()).toList(),
                o.has("dye") ? o.get("dye").getAsInt() : null, o.has("shiny"), list(o, "has").asList().stream().map(e -> e.getAsString()).toList(), o.has("skin") ? "skin:" + o.get("skin").getAsString() : null));
        }
        String problem = null;
        for (var where : list(saved, "packs")) {
            var path = Path.of(where.getAsString());
            if (!Files.exists(path)) { if (problem == null) problem = "its resource pack isn't at " + path; continue; }
            try { packs.add(Pack.open(source, path, format)); return; } catch (IOException | RuntimeException e) { problem = locked(path); }
        }
        problems.put(source, problem);
    }

    /** A pack that looked fine until one of its files was needed. */
    void unreadable(Pack pack) { problems.put(pack.source, locked(pack.where)); }
    private static String locked(Path pack) { return "its resource pack " + pack + " can't be read. Turn off its protection against unzipping on the test server"; }

    private static JsonArray list(JsonObject from, String name) { return from.has(name) ? from.getAsJsonArray(name) : new JsonArray(); }

    /** Null when it isn't known. */
    Custom of(String id) { return items.get(id); }
    boolean knows(String source) { return sources.contains(source); }
    List<String> names(String source) { return items.keySet().stream().filter(i -> i.startsWith(source + ":")).map(i -> i.substring(source.length() + 1)).toList(); }
}
