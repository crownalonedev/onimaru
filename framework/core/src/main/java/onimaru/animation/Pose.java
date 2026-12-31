package onimaru.animation;

/** Where the middle of something is, how it's turned and how big it is. */
public record Pose(Point at, Turn turn, Point size) {
    private static final Point MIDDLE = new Point(-.5, -.5, -.5);

    /** Where a spot of the thing itself ends up. */
    public Point place(Point spot) { return at.plus(turn.of(size.times(spot))); }

    /** Where the corner is that the game hangs blocks from. */
    public Point corner() { return place(MIDDLE); }

    /** What the game shows part of the way. It moves blocks by their corner, so while one turns its middle wanders a little. */
    public Pose between(Pose to, double part, boolean block) {
        var turned = turn.between(to.turn, part);
        var sized = size.between(to.size, part);
        var middle = block ? corner().between(to.corner(), part).minus(turned.of(sized.times(MIDDLE))) : at.between(to.at, part);
        return new Pose(middle, turned, sized);
    }

    /** The most that any corner of a one-block thing is apart. */
    public double far(Pose other) {
        double most = 0;
        for (int i = 0; i < 8; i++) {
            var corner = new Point((i & 1) - .5, (i >> 1 & 1) - .5, (i >> 2) - .5);
            most = Math.max(most, place(corner).minus(other.place(corner)).length());
        }
        return most;
    }
}
