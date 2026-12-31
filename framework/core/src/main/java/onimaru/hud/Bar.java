package onimaru.hud;

import onimaru.text.Job;
import onimaru.text.Text;

import java.util.Set;

/** A boss bar: a line of words at the top of the screen with a colored bar under it. {@code fill} goes from 0 to 1. */
public record Bar(Tint tint, Text words, double fill, int parts) {
    private static final Set<Integer> PARTS = Set.of(1, 6, 10, 12, 20);

    /** The only colors the game has for these bars. */
    public enum Tint { PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE }

    public Bar {
        fill = fill > 0 ? Math.min(fill, 1) : 0;                     // also when it isn't a number, such as 0 of 0
        if (!PARTS.contains(parts)) throw new IllegalArgumentException("The game can split a bar into 6, 10, 12 or 20 parts, not " + parts + ".");
    }

    /** A full bar. */
    public static Bar of(Tint tint, Text words) { return new Bar(tint, words, 1, 1); }
    public static Bar of(Tint tint, String words) { return of(tint, Text.of(Job.VALUE, words)); }

    /** How much of it is filled, from 0 to 1. */
    public Bar fill(double fill) { return new Bar(tint, words, fill, parts); }
    /** The same as an amount of a total, such as {@code fill(health, maxHealth)}. */
    public Bar fill(double now, double most) { return fill(now / most); }
    /** Splits it with small lines into 6, 10, 12 or 20 parts. */
    public Bar parts(int parts) { return new Bar(tint, words, fill, parts); }
}
