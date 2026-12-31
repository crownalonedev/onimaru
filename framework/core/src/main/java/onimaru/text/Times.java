package onimaru.text;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Pattern;

/** Lengths of time as people write them: 30s, 10m, 2h, 1d or 1d12h. */
public final class Times {
    private static final Pattern WHOLE = Pattern.compile("(?:\\d{1,6}[smhdw]){1,5}+"), PART = Pattern.compile("(\\d{1,6})([smhdw])");

    private Times() { }

    /** Null when it isn't one. */
    public static Duration read(String words) {
        if (words.length() > 60) return null;
        var low = words.toLowerCase(Locale.ROOT).replace(" ", "");
        if (!WHOLE.matcher(low).matches()) return null;
        long seconds = 0;
        for (var m = PART.matcher(low); m.find(); ) seconds += Long.parseLong(m.group(1)) * switch (m.group(2)) { case "s" -> 1; case "m" -> 60; case "h" -> 3_600; case "d" -> 86_400; default -> 604_800; };
        return Duration.ofSeconds(seconds);
    }

    /** All of it, such as "1d12h30s", so {@link #read} gives the same time back. For players, use {@code Details.time}. */
    public static String write(Duration time) {
        var out = new StringBuilder();
        long left = time.toSeconds();
        long[] sizes = {86_400, 3_600, 60, 1};
        for (int i = 0; i < 4; i++) { if (left >= sizes[i]) out.append(left / sizes[i]).append("dhms".charAt(i)); left %= sizes[i]; }
        return out.isEmpty() ? "0s" : out.toString();
    }
}
