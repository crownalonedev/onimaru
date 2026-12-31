package onimaru.config;

import onimaru.command.Command;
import onimaru.menu.Icon;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Text;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Settings in a file that the server owner can change. A record says what there is, and one made in code has the plugin's own values.
 * After a mistake in the file the rest still counts, and {@link #problems} says what is wrong and in which line. A file that can't be used
 * at all changes nothing: the last settings that worked stay, also after a restart, from the copy in the folder last-good.
 * New settings are added to an old file, and everything the owner wrote stays as it is.
 */
public final class Config<T extends Record> {
    private static final int MOST = 8;
    private final Path file;
    private final T usual;
    private final Kind.Group kind;
    private final Function<Icon, String> icons;
    private final Consumer<Config<?>> after;
    private final List<Consumer<T>> then = new ArrayList<>();
    /** Null until the first time a file could be read. */
    private volatile T now;
    private List<String> problems = List.of();

    private Config(Path file, T usual, Function<Icon, String> icons, Consumer<Config<?>> after) {
        this.file = file;
        this.usual = usual;
        this.icons = icons;
        this.after = after;
        kind = new Kind.Group(usual.getClass(), "");
        text();                                                             // finds settings without a value while the plugin is made
        read();
        after.accept(this);
    }

    /** Reads the file, or makes it. In a plugin use {@code onimaru.config(name, usual)}, which also knows the server's items. */
    public static <T extends Record> Config<T> of(Path file, T usual) { return of(file, usual, icon -> null, c -> { }); }
    /** {@code icons} says what's wrong with an item, or null. {@code after} runs each time the file was read. */
    public static <T extends Record> Config<T> of(Path file, T usual, Function<Icon, String> icons, Consumer<Config<?>> after) { return new Config<>(file, usual, icons, after); }

    /** A staff command that reads the files again and tells what's wrong with them, to put inside another: {@code .sub(Config.command("kits.admin", config))}. */
    public static Command command(String permission, Config<?>... files) {
        return Command.of("reload", "Read the settings again.").permission(permission).console().runs(c -> {
            var wrong = Arrays.stream(files).flatMap(f -> f.reload().stream()).toList();
            if (wrong.isEmpty()) { c.success(Text.of(Job.LABEL, "The settings are read again.")); return; }
            var count = "The settings have " + (wrong.size() == 1 ? "a problem" : wrong.size() + " problems");
            c.caller().tell(Text.of(Job.DANGER, count + ":"), Stream.concat(wrong.stream().limit(MOST).map(w -> Text.of(Job.LABEL, w)),
                wrong.size() > MOST ? Stream.of(Text.of(Job.QUIET, "And " + (wrong.size() - MOST) + " more. The console shows all of them.")) : Stream.of()).toList());
            c.caller().play(Cue.DENY);
        });
    }

    /** The settings now. Ask each time instead of keeping them, so a reload counts everywhere. */
    public T get() { return now; }

    /** Everything wrong with the file, in words for the server owner. */
    public List<String> problems() { return problems; }

    /** Does something with the settings now, and again after each reload: {@code config.then(s -> onimaru.sounds(s.sounds()))}. */
    public Config<T> then(Consumer<T> use) { then.add(use); use.accept(now); return this; }

    /** Reads the file again. If it can't be read at all, the settings stay as they were. Returns the {@link #problems}. */
    public List<String> reload() {
        read();
        then.forEach(use -> use.accept(now));
        after.accept(this);
        return problems;
    }

    /** What the file looks like with the plugin's own values. */
    public String text() {
        var out = new Writing(new HashSet<>());
        kind.write(usual, out);
        return out.toString().stripLeading();
    }

    private void read() {
        try {
            if (!Files.exists(file)) { save(file, text()); now = usual; problems = List.of(); keep(text()); return; }
            var text = Files.readString(file).replace("\uFEFF", "");      // Notepad can put that in front
            if (!text.isEmpty() && !text.endsWith("\n")) text += "\n";      // text of many lines means something else without it
            var in = new Reading(file.getFileName().toString(), text.lines().toList(), icons);
            var value = value(text, in);
            if (in.adds()) {
                var whole = String.join(text.contains("\r\n") ? "\r\n" : "\n", in.whole()) + (text.contains("\r\n") ? "\r\n" : "\n");
                if (same(value, whole)) save(file, text = whole); else in.problems().add(file.getFileName() + ": New settings couldn't be added to the file. The plugin uses its own values for them.");
            }
            now = value;
            problems = List.copyOf(in.problems());
            keep(text);
        } catch (CharacterCodingException no) { stuck("isn't saved as UTF-8. Choose that when you save it.");
        } catch (MarkedYAMLException no) { stuck(broken(no));
        } catch (Unfit no) { stuck("can't be used: " + no.getMessage());
        } catch (YAMLException no) { stuck("can't be read: " + no.getMessage());
        } catch (IOException | UncheckedIOException no) { stuck("can't be opened: " + no.getMessage()); }
    }

    private T value(String text, Reading in) throws Unfit {
        var node = new Yaml(new LoaderOptions()).compose(new StringReader(text));
        @SuppressWarnings("unchecked") var value = (T) kind.read(node, usual, "", 0, in);
        return value;
    }

    /** Whether the file with the new settings in it means exactly the same. */
    private boolean same(T value, String whole) {
        try {
            var again = new Reading("", whole.lines().toList(), icons);
            return value.equals(value(whole, again)) && !again.adds();
        } catch (YAMLException | Unfit no) { return false; }
    }

    /** Keeps a copy for when the file breaks. The settings count even if that fails. */
    private void keep(String text) {
        try {
            if (!Files.exists(good()) || !Arrays.equals(Files.readAllBytes(good()), text.getBytes(StandardCharsets.UTF_8))) save(good(), text);
        } catch (IOException no) {
            problems = Stream.concat(problems.stream(), Stream.of(file.getFileName() + ": The copy in last-good couldn't be saved: " + no.getMessage())).toList();
        }
    }

    private Path good() { return file.resolveSibling("last-good").resolve(file.getFileName()); }

    /** The plugin's own settings could be cheaper or allow more than the owner's, so they never replace a file that is there. */
    private void stuck(String why) {
        problems = List.of(file.getFileName() + " " + why + " Until then the old settings stay.");
        if (now != null) return;
        try {
            var text = Files.readString(good());
            now = value(text, new Reading(file.getFileName().toString(), text.lines().toList(), icons));
        } catch (IOException | YAMLException | Unfit no) {
            throw new IllegalStateException(file.getFileName() + " " + why + " There are no older settings to use, so the plugin can't start. Fix the file, or delete it to get a new one.");
        }
    }

    private static String broken(MarkedYAMLException no) {
        var mark = no.getProblemMark();
        int line = mark == null ? 0 : mark.getLine() + 1;
        var about = String.valueOf(no.getProblem());
        return "can't be read, because of line " + line + (line > 1 ? " or the one before it. " : ". ")
            + (about.contains("\\t") || about.contains("TAB") ? "Use spaces there, not the Tab key."
            : about.contains("mapping values are not allowed") ? "Look for a colon inside text without quotes, or a line that starts too far to the right."
            : "Look for a missing quote or colon, or a line that starts too far to the left or right.");
    }

    /** Through a second file, so a crash in the middle can't leave half of one. */
    private static void save(Path file, String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        var next = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(next, text);
        try { Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); } catch (AtomicMoveNotSupportedException no) { Files.move(next, file, StandardCopyOption.REPLACE_EXISTING); }
    }
}
