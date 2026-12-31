package onimaru.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/** A resource pack, as a zip or a folder. Newer packs keep some files apart for some versions of the game; those come first. */
final class Pack implements AutoCloseable {
    /** The plugin it belongs to, such as {@code nexo}. */
    final String source;
    final Path where;
    private final Path folder;
    private final ZipFile zip;
    /** Where to look, in order. */
    private final List<String> places = new ArrayList<>();

    private Pack(String source, Path where, Path folder, ZipFile zip) { this.source = source; this.where = where; this.folder = folder; this.zip = zip; }

    /** {@code format} is the game's number for the packs it reads. */
    static Pack open(String source, Path where, int format) throws IOException {
        var pack = Files.isDirectory(where) ? new Pack(source, where, where, null) : new Pack(source, where, null, new ZipFile(where.toFile()));
        try {
            var about = pack.exact("pack.mcmeta");
            if (about == null) throw new IOException("There is no pack.mcmeta in it.");
            JsonObject all;
            try (about) { all = JsonParser.parseString(new String(about.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject(); }
            // The last one that fits wins in the game.
            if (all.has("overlays")) for (var e : all.getAsJsonObject("overlays").getAsJsonArray("entries")) { var o = e.getAsJsonObject(); if (fits(o, format)) pack.places.addFirst(o.get("directory").getAsString() + "/"); }
            pack.places.add("");
            return pack;
        } catch (IOException | RuntimeException problem) { pack.close(); throw problem; }
    }

    private static boolean fits(JsonObject entry, int format) {
        if (entry.has("min_format") && entry.has("max_format")) return format >= major(entry.get("min_format")) && format <= major(entry.get("max_format"));
        var formats = entry.get("formats");
        if (formats == null) return false;
        if (formats.isJsonObject()) return format >= major(formats.getAsJsonObject().get("min_inclusive")) && format <= major(formats.getAsJsonObject().get("max_inclusive"));
        if (formats instanceof JsonArray both) return both.size() == 2 && format >= both.get(0).getAsInt() && format <= both.get(1).getAsInt();
        return formats.getAsInt() == format;
    }

    /** Written as 75 or as [75, 0]. */
    private static int major(JsonElement number) { return number.isJsonArray() ? number.getAsJsonArray().get(0).getAsInt() : number.getAsInt(); }

    /** The file, or null. */
    InputStream open(String path) throws IOException {
        for (var place : places) { var found = exact(place + path); if (found != null) return found; }
        return null;
    }

    private InputStream exact(String path) throws IOException {
        if (zip == null) { var file = folder.resolve(path).normalize(); return file.startsWith(folder.normalize()) && Files.isRegularFile(file) ? new ByteArrayInputStream(Files.readAllBytes(file)) : null; }
        var entry = zip.getEntry(path);
        return entry == null || entry.isDirectory() ? null : new ByteArrayInputStream(zip.getInputStream(entry).readAllBytes());
    }

    @Override public void close() throws IOException { if (zip != null) zip.close(); }
}
