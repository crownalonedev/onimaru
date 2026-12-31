package onimaru.animation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/** How something speeds up and slows down on its way to a key. */
public final class Ease {
    private static final Map<String, Ease> NAMED = new LinkedHashMap<>();
    /** At an even speed. */
    public static final Ease LINEAR = add("linear", t -> t);
    /** Stays put, then jumps there. */
    public static final Ease HOLD = add("hold", t -> t < 1 ? 0 : 1);
    static {
        family("sine", t -> 1 - Math.cos(t * Math.PI / 2));
        family("quad", t -> t * t);
        family("cubic", t -> t * t * t);
        family("quart", t -> t * t * t * t);
        family("expo", t -> t == 0 ? 0 : Math.pow(2, 10 * t - 10));
        family("circ", t -> 1 - Math.sqrt(1 - t * t));
        family("back", t -> t * t * (2.70158 * t - 1.70158));
        family("elastic", t -> t == 0 || t == 1 ? t : -Math.pow(2, 10 * t - 10) * Math.sin((t * 10 - 10.75) * 2 * Math.PI / 3));
        family("bounce", t -> 1 - bounce(1 - t));
    }

    private final String name;
    private final DoubleUnaryOperator curve;

    private Ease(String name, DoubleUnaryOperator curve) { this.name = name; this.curve = curve; }

    private static Ease add(String name, DoubleUnaryOperator curve) { var ease = new Ease(name, curve); NAMED.put(name, ease); return ease; }

    private static void family(String name, DoubleUnaryOperator in) {
        add(name + "-in", in);
        add(name + "-out", t -> 1 - in.applyAsDouble(1 - t));
        add(name + "-in-out", t -> t < .5 ? in.applyAsDouble(2 * t) / 2 : 1 - in.applyAsDouble(2 - 2 * t) / 2);
    }

    private static double bounce(double t) {
        for (double[] hop : new double[][]{{1 / 2.75, 0, 0}, {2 / 2.75, 1.5 / 2.75, .75}, {2.5 / 2.75, 2.25 / 2.75, .9375}}) if (t < hop[0]) return 7.5625 * (t - hop[1]) * (t - hop[1]) + hop[2];
        return 7.5625 * (t - 2.625 / 2.75) * (t - 2.625 / 2.75) + .984375;
    }

    /** Every one there is, such as {@code bounce-out}. */
    public static Map<String, Ease> named() { return Collections.unmodifiableMap(NAMED); }

    /** From 0 to 1. Some go past 1 on the way. */
    public double at(double part) { return part <= 0 ? 0 : part >= 1 ? 1 : curve.applyAsDouble(part); }

    @Override public String toString() { return name; }
}
