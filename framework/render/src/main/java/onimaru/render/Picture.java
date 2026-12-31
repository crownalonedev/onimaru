package onimaru.render;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** A drawn menu. {@code mistakes} are wrong in the menu itself; {@code notes} are things the picture can't show properly yet. */
public record Picture(BufferedImage image, List<String> mistakes, List<String> notes) {
    public Path save(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            ImageIO.write(image, "png", file.toFile());
            return file;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
