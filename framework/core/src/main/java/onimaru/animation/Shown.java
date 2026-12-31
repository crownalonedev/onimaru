package onimaru.animation;

import onimaru.menu.Icon;
import onimaru.text.Text;

import java.util.List;

/** What a display shows. */
public sealed interface Shown {
    /** {@code real} is the server's own item when the plugin gave one, or null. */
    record Item(Icon icon, Object real) implements Shown { }
    /** By name, with its state if that matters: {@code oak_log[axis=x]}. */
    record Block(String name) implements Shown { }
    /** Lines, from the top. */
    record Words(List<Text> lines) implements Shown { public Words { lines = List.copyOf(lines); } }
}
