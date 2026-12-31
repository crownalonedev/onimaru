package onimaru.render;

final class Pixels {
    /** The game's brightest light, from its shader lightmap.fsh. Items and letters get it, the rest of a menu doesn't. */
    static final double LIGHT = 252 / 255d;

    private Pixels() { }

    static int lit(int rgb) {
        int out = rgb & 0xFF000000;
        for (int shift : new int[]{16, 8, 0}) out |= (int) Math.round((rgb >> shift & 255) * LIGHT) << shift;
        return out;
    }

    /** One see-through color on top of another. */
    static int over(int below, int above) {
        double a = (above >>> 24) / 255d, b = (below >>> 24) / 255d * (1 - a), all = a + b;
        if (all == 0) return 0;
        int out = (int) Math.round(all * 255) << 24;
        for (int shift : new int[]{16, 8, 0}) out |= (int) Math.round(((above >> shift & 255) * a + (below >> shift & 255) * b) / all) << shift;
        return out;
    }
}
