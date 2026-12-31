package onimaru.animation;

/** Which way something is turned, the way the game keeps it. */
public record Turn(double x, double y, double z, double w) {
    public static final Turn NONE = new Turn(0, 0, 0, 1);

    /** First it rolls (z), then tips (x), then spins (y), so a tipped sword still spins around a line going straight up. */
    public static Turn degrees(double x, double y, double z) { return around(0, 1, 0, y).then(around(1, 0, 0, x)).then(around(0, 0, 1, z)); }

    private static Turn around(double x, double y, double z, double degrees) {
        double half = Math.toRadians(degrees) / 2, s = Math.sin(half);
        return new Turn(x * s, y * s, z * s, Math.cos(half));
    }

    /** This turn of something that was already turned by the other one. */
    public Turn then(Turn b) {
        return new Turn(w * b.x + x * b.w + y * b.z - z * b.y, w * b.y - x * b.z + y * b.w + z * b.x, w * b.z + x * b.y - y * b.x + z * b.w, w * b.w - x * b.x - y * b.y - z * b.z);
    }

    public Point of(Point p) {
        var axis = new Point(x, y, z);
        var once = axis.cross(p).times(2);
        return p.plus(once.times(w)).plus(axis.cross(once));
    }

    /** The shortest way there, at an even speed. The game does the same, which is why half a turn or more has to go in steps. */
    public Turn between(Turn to, double part) {
        double dot = x * to.x + y * to.y + z * to.z + w * to.w, near = Math.abs(dot), a = 1 - part, b = part;
        if (1 - near > 1e-6) { double angle = Math.acos(near), s = Math.sin(angle); a = Math.sin(angle * a) / s; b = Math.sin(angle * b) / s; }
        if (dot < 0) b = -b;
        double nx = a * x + b * to.x, ny = a * y + b * to.y, nz = a * z + b * to.z, nw = a * w + b * to.w, size = Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
        return new Turn(nx / size, ny / size, nz / size, nw / size);
    }

    /** How many degrees apart. */
    public double degreesTo(Turn to) { return Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(x * to.x + y * to.y + z * to.z + w * to.w)))); }
}
