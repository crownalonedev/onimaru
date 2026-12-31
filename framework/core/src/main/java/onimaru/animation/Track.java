package onimaru.animation;

import java.util.List;

/** One thing that moves, as the file has it. */
record Track(String name, Kind kind, Facing facing, boolean bright, List<Key<String>> shows, List<Key<Point>> position, List<Key<Point>> rotation, List<Key<Point>> scale) {
    enum Kind { ITEM, BLOCK, TEXT }

    /** {@code ease} is how it gets there from the key before it. */
    record Key<T>(int at, T to, Ease ease) { }

    /** With {@code before} it's where it was right before that tick, which is only different at a jump. */
    Pose pose(double tick, boolean before) {
        var turned = value(rotation, tick, before, Point.ZERO);
        return new Pose(value(position, tick, before, Point.ZERO), Turn.degrees(turned.x(), turned.y(), turned.z()), value(scale, tick, before, Point.ONE));
    }

    /** What is shown, as written, or null for nothing. */
    String shown(double tick) {
        String now = null;
        for (var key : shows) if (key.at <= tick) now = key.to;
        return now;
    }

    private static Point value(List<Key<Point>> keys, double tick, boolean before, Point without) {
        if (keys.isEmpty()) return without;
        if (tick <= keys.getFirst().at) return keys.getFirst().to;
        for (int i = 1; i < keys.size(); i++) {
            var from = keys.get(i - 1);
            var to = keys.get(i);
            if (before && tick == to.at) return to.ease == Ease.HOLD ? from.to : to.to;
            if (tick < to.at) return from.to.between(to.to, to.ease.at((tick - from.at) / (to.at - from.at)));
        }
        return keys.getLast().to;
    }
}
