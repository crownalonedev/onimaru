package onimaru.animation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Where animations are read from. */
public interface AnimationFiles {
    /** The whole file, or null. */
    String read(String name);
    List<String> names();

    /** Every {@code .json} file in a folder. */
    static AnimationFiles in(Path folder) {
        return new AnimationFiles() {
            @Override public String read(String name) {
                if (!name.matches("[\\w-]+")) return null;                    // never a path to somewhere else
                var file = folder.resolve(name + ".json");
                try { return Files.isRegularFile(file) ? Files.readString(file) : null; } catch (IOException e) { throw new UncheckedIOException(e); }
            }
            @Override public List<String> names() {
                if (!Files.isDirectory(folder)) return List.of();
                try (var all = Files.list(folder)) { return all.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".json")).map(f -> f.substring(0, f.length() - 5)).sorted().toList(); } catch (IOException e) { throw new UncheckedIOException(e); }
            }
        };
    }
}
