package onimaru.animation;

/** A place or a size in blocks: x to the right for someone looking at the front, y up, z toward them. */
public record Point(double x, double y, double z) {
    public static final Point ZERO = new Point(0, 0, 0), ONE = new Point(1, 1, 1);

    public Point plus(Point p) { return new Point(x + p.x, y + p.y, z + p.z); }
    public Point minus(Point p) { return new Point(x - p.x, y - p.y, z - p.z); }
    public Point times(double by) { return new Point(x * by, y * by, z * by); }
    public Point times(Point p) { return new Point(x * p.x, y * p.y, z * p.z); }
    public Point between(Point to, double part) { return new Point(x + (to.x - x) * part, y + (to.y - y) * part, z + (to.z - z) * part); }
    public double dot(Point p) { return x * p.x + y * p.y + z * p.z; }
    public Point cross(Point p) { return new Point(y * p.z - z * p.y, z * p.x - x * p.z, x * p.y - y * p.x); }
    public double length() { return Math.sqrt(dot(this)); }
}
