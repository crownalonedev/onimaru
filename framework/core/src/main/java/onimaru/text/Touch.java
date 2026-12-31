package onimaru.text;

import onimaru.menu.Viewer;

import java.util.List;
import java.util.function.Consumer;

/** What happens when a player points at or clicks words in chat. {@code hover} may be empty and {@code click} null. */
public record Touch(List<Text> hover, Click click) {
    public sealed interface Click { }
    /** Runs code. Works once for each player, for five minutes. */
    public record Run(Consumer<Viewer> run) implements Click { }
    /** Puts words in the player's chat box, without sending them. */
    public record Suggest(String words) implements Click { }
    public record Copy(String words) implements Click { }
    public record Open(String address) implements Click { }

    public Touch { hover = List.copyOf(hover); }
}
