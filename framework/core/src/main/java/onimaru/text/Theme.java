package onimaru.text;

import java.util.EnumMap;
import java.util.Map;

/** Which color each job gets. A server can change these; plugins never need to. */
public final class Theme {
    private static final Theme STANDARD = new Theme(Map.ofEntries(
        Map.entry(Job.NAME, Color.hex("FFFFFF")), Map.entry(Job.HEADING, Color.hex("FFFFFF")), Map.entry(Job.LABEL, Color.hex("AAAAAA")),
        Map.entry(Job.VALUE, Color.hex("FFFFFF")), Map.entry(Job.MONEY, Color.hex("5CF07A")), Map.entry(Job.ACTION, Color.hex("FFE94F")),
        Map.entry(Job.DANGER, Color.hex("FF6262")), Map.entry(Job.CONFIRM, Color.hex("5CF07A")), Map.entry(Job.QUIET, Color.hex("85858F")),
        Map.entry(Job.TITLE, Color.hex("404040")), Map.entry(Job.TITLE_NAME, Color.hex("404040"))));

    private final Map<Job, Color> colors;

    private Theme(Map<Job, Color> colors) { this.colors = new EnumMap<>(colors); }

    /** The approved Onimaru look. */
    public static Theme standard() { return STANDARD; }

    public Theme with(Job job, Color color) {
        var changed = new Theme(colors);
        changed.colors.put(job, color);
        return changed;
    }

    /** Several at once, such as the colors in a config. */
    public Theme with(Map<Job, Color> some) {
        var changed = new Theme(colors);
        changed.colors.putAll(some);
        return changed;
    }

    public Color color(Text.Part part) {
        return switch (part.job()) {
            case CUSTOM -> part.custom();
            case NAME, HEADING -> part.shade() == null ? colors.get(part.job()) : part.shade().bright();
            case TITLE_NAME -> part.shade() == null ? colors.get(Job.TITLE_NAME) : part.shade().dark();
            default -> colors.get(part.job());
        };
    }
}
