package onimaru.menu;

import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The lines under a button's name: an optional gray line, then headings with bullets. */
public final class Details {
    /** Formats aren't safe to share between threads, and are slow to make. */
    private static final ThreadLocal<DecimalFormat> WHOLE = format("#,##0"), CENTS = format("#,##0.00");

    private final Shade shade;
    private final List<Text> lines = new ArrayList<>();
    private boolean headed;

    Details(Shade shade) { this.shade = shade; }

    /** A short gray sentence. */
    public Details about(String sentence) { lines.add(Text.of(Job.LABEL, sentence)); return this; }

    /** A quieter line, such as the category an item belongs to. */
    public Details under(String words) { lines.add(Text.of(Job.QUIET, words)); return this; }

    public Details heading(String words) {
        lines.add(Text.BLANK);
        lines.add(Text.heading(words, shade));
        headed = true;
        return this;
    }

    public Details value(String label, Object value) { return bullet(label, Job.VALUE, String.valueOf(value)); }

    /** An amount of money, shown in green: a price or a total. For what's left afterwards, use {@link #value} with {@link #dollars}. */
    public Details money(String label, double amount) { return bullet(label, Job.MONEY, dollars(amount)); }

    /** Something in the player's favor, in green: {@code good("Status", "Ready")}. */
    public Details good(String label, Object value) { return bullet(label, Job.CONFIRM, String.valueOf(value)); }

    /** Something that stops the player, in red: {@code bad("Status", "Locked")}. */
    public Details bad(String label, Object value) { return bullet(label, Job.DANGER, String.valueOf(value)); }

    /** The two biggest parts of a time, such as "5h 59m" or "42s". Rounded up, so a wait never shows as 0s. */
    public static String time(Duration time) {
        long seconds = Math.max(0, time.plusNanos(999_999_999).toSeconds());
        long[] amounts = {seconds / 86_400, seconds / 3600 % 24, seconds / 60 % 60, seconds % 60};
        for (int i = 0; i < 3; i++) if (amounts[i] > 0) return amounts[i] + "" + "dhms".charAt(i) + (amounts[i + 1] > 0 ? " " + amounts[i + 1] + "dhms".charAt(i + 1) : "");
        return seconds + "s";
    }

    public static String dollars(double amount) {
        var value = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
        boolean whole = value.stripTrailingZeros().scale() <= 0;
        return (value.signum() < 0 ? "-$" : "$") + (whole ? WHOLE : CENTS).get().format(value.abs());
    }

    private static ThreadLocal<DecimalFormat> format(String pattern) { return ThreadLocal.withInitial(() -> new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.US))); }

    private Details bullet(String label, Job job, String value) {
        if (!headed) heading("Details");
        lines.add(Text.heading(" • ", shade).plus(Job.LABEL, label + ": ").plus(job, value));
        return this;
    }

    List<Text> lines() { return lines; }
}
