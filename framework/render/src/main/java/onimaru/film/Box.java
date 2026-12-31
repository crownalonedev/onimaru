package onimaru.film;

import onimaru.animation.Point;
import onimaru.animation.Pose;
import onimaru.animation.Turn;
import onimaru.render.Shapes;

/** The turned box around something. */
record Box(Point middle, Point[] axes, double[] half) {
    static Box of(Shapes.Shape shape, Pose pose) { return of(shape, pose, pose.turn()); }

    /** With another turn, for things that face the player. */
    static Box of(Shapes.Shape shape, Pose pose, Turn turn) {
        var center = shape.least().plus(shape.most()).times(.5);
        var size = shape.most().minus(shape.least());
        Point x = shape.lean().of(new Point(1, 0, 0)).times(pose.size()), y = shape.lean().of(new Point(0, 1, 0)).times(pose.size()), z = shape.lean().of(new Point(0, 0, 1)).times(pose.size());
        return new Box(pose.at().plus(turn.of(shape.lean().of(center).times(pose.size()))), new Point[]{unit(turn.of(x)), unit(turn.of(y)), unit(turn.of(z))},
            new double[]{Math.max(size.x() * x.length(), .01) / 2, Math.max(size.y() * y.length(), .01) / 2, Math.max(size.z() * z.length(), .01) / 2});
    }

    private static Point unit(Point p) { double n = p.length(); return n < 1e-9 ? new Point(1, 0, 0) : p.times(1 / n); }

    private double reach(Point axis) { return Math.abs(axes[0].dot(axis)) * half[0] + Math.abs(axes[1].dot(axis)) * half[1] + Math.abs(axes[2].dot(axis)) * half[2]; }

    Point corner(int i) { return middle.plus(axes[0].times((i & 1) == 0 ? -half[0] : half[0])).plus(axes[1].times((i & 2) == 0 ? -half[1] : half[1])).plus(axes[2].times((i & 4) == 0 ? -half[2] : half[2])); }

    /** How far they are inside each other, or 0. */
    double overlap(Box other) {
        var apart = other.middle.minus(middle);
        double least = Double.MAX_VALUE;
        var all = new Point[15];
        for (int i = 0; i < 3; i++) { all[i] = axes[i]; all[3 + i] = other.axes[i]; for (int k = 0; k < 3; k++) all[6 + i * 3 + k] = axes[i].cross(other.axes[k]); }
        for (var axis : all) {
            double length = axis.length();
            if (length < 1e-6) continue;
            var unit = axis.times(1 / length);
            double inside = reach(unit) + other.reach(unit) - Math.abs(apart.dot(unit));
            if (inside <= 0) return 0;
            least = Math.min(least, inside);
        }
        return least;
    }
}
