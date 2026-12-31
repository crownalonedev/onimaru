package onimaru.text;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The look of one category: a glass color, a bright color for descriptions and a dark one for the gray title bar. */
public record Shade(String glass, Color bright, Color dark) {
    public static final Shade
        ORANGE = of("orange", "FFB066", "9A5312"), BROWN = of("brown", "E0AC74", "70461F"), PINK = of("pink", "FF9EC0", "A0325E"),
        GRAY = of("gray", "C3CAD6", "3F4652"), RED = of("red", "FF8577", "A32218"), CYAN = of("cyan", "66D9C9", "0E6A60"),
        AQUA = of("light_blue", "4FE3F0", "0B6E86"), BLUE = of("blue", "8FB4FF", "1F3FA0"), MAGENTA = of("magenta", "F29BE9", "8E2A86"),
        PURPLE = of("purple", "CDA8FF", "5A2E9E"), SILVER = of("light_gray", "DCE2EA", "4A5460"), WHITE = of("white", "F6EBDD", "6E5A3E"),
        GREEN = of("lime", "5CF07A", "1F6B2F");

    private static final Map<String, Shade> NAMED = new LinkedHashMap<>();
    static {
        Object[] all = {"red", RED, "orange", ORANGE, "brown", BROWN, "green", GREEN, "cyan", CYAN, "aqua", AQUA, "blue", BLUE, "purple", PURPLE, "magenta", MAGENTA, "pink", PINK, "white", WHITE, "silver", SILVER, "gray", GRAY};
        for (int i = 0; i < all.length; i += 2) NAMED.put((String) all[i], (Shade) all[i + 1]);
    }

    /** The names people can write for the shades above, such as "red". */
    public static Map<String, Shade> named() { return Collections.unmodifiableMap(NAMED); }

    public static Shade of(String glass, String bright, String dark) { return new Shade(glass, Color.hex(bright), Color.hex(dark)); }
}
