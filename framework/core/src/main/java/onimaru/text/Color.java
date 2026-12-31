package onimaru.text;

/** A plain screen color. */
public record Color(int rgb) {
    public Color { rgb &= 0xFFFFFF; }

    public static Color hex(String hex) { return new Color(Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16)); }

    public String hex() { return "%06X".formatted(rgb); }

    /** How far apart two colors are for reading: 1 is the same, 21 is black on white. */
    public double contrast(Color other) {
        double a = light(), b = other.light();
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    private double light() { return .2126 * linear(rgb >> 16) + .7152 * linear(rgb >> 8 & 255) + .0722 * linear(rgb & 255); }

    private static double linear(int channel) {
        double c = channel / 255d;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }
}
