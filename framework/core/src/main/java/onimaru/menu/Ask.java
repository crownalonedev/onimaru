package onimaru.menu;

import onimaru.command.Arg;
import onimaru.command.Caller;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * A box where a player types something, such as a new name or an amount. What they type is checked like a command's argument, and after a mistake
 * the box comes back and says why. When it's done, the menu they came from opens again, unless your code opens another or closes it.
 */
public final class Ask<T> {
    /** Everything in the box, as plain data. {@code about} and {@code wrong} may be null. */
    public record Box(Text title, Text about, Text wrong, Text label, String start, int most, Text button, Text cancel) { }

    private final Text title;
    private final Arg<T> what;
    private String about, start = "", button = "Done";
    private int most = 32;
    private BiFunction<Viewer, T, String> check = (v, answer) -> null;
    private BiConsumer<Viewer, T> then;
    private Consumer<Viewer> cancel = v -> { };

    private Ask(Text title, Arg<T> what) { this.title = title; this.what = what; }

    /** {@code what} is any argument that commands have too: {@code Ask.of("Rename Home", Shade.ORANGE, Arg.text("name"))}. */
    public static <T> Ask<T> of(String title, Shade shade, Arg<T> what) { return new Ask<>(Text.name(title, shade), what); }

    /** One short sentence above the box. */
    public Ask<T> about(String about) { this.about = about; return this; }
    /** What's in the box already, such as the old name. */
    public Ask<T> start(String start) { this.start = start; return this; }
    /** The most letters someone can type. 32 without this. */
    public Ask<T> most(int letters) {
        if (letters < 1 || letters > 256) throw new IllegalArgumentException("A box holds 1 to 256 letters, not " + letters + ".");
        most = letters;
        return this;
    }
    /** What the button does, in one or two words, such as "Rename". */
    public Ask<T> button(String words) { button = words; return this; }
    /** Says why an answer can't be used, such as "You already have a home called Castle.", or null when it's fine. */
    public Ask<T> check(BiFunction<Viewer, T, String> check) { this.check = check; return this; }
    /** What to do with the answer. */
    public Ask<T> then(BiConsumer<Viewer, T> then) { this.then = then; return this; }
    /** Something to do when they cancel or press Escape. The menu they came from opens by itself. */
    public Ask<T> cancel(Consumer<Viewer> cancel) { this.cancel = cancel; return this; }

    /** For the server and the test tools: the box, after a mistake with what was typed still in it. */
    public Box box(String wrong, String typed) {
        if (then == null) throw new IllegalStateException("This box does nothing with the answer. Give it then(...).");
        var name = what.name();
        var text = typed != null ? typed : start;
        return new Box(title, about == null ? null : Text.of(Job.VALUE, about), wrong == null ? null : Text.of(Job.DANGER, wrong), Text.of(Job.VALUE, Character.toUpperCase(name.charAt(0)) + name.substring(1)),
            text.length() > most ? text.substring(0, most) : text, most, Text.of(Job.VALUE, button), Text.of(Job.VALUE, "Cancel"));
    }

    /** For the server and the test tools: checks an answer, and gives back what to do with it. The message of the exception is for the player. */
    public Runnable read(Viewer viewer, Caller caller, String typed) {
        // The game keeps these limits too, but a changed game can send anything.
        var clean = typed.replaceAll("[\\p{Cc}\\p{Cf}§]", "").strip();
        if (clean.isEmpty()) throw new IllegalArgumentException("Type the " + what.name() + " first.");
        if (clean.length() > most) throw new IllegalArgumentException("That's too long. Use " + most + " letters at most.");
        var answer = what.read(clean, caller);
        var wrong = check.apply(viewer, answer);
        if (wrong != null) throw new IllegalArgumentException(wrong);
        return () -> then.accept(viewer, answer);
    }

    public void canceled(Viewer viewer) { cancel.accept(viewer); }
}
