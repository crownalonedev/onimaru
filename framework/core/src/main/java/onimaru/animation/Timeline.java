package onimaru.animation;

import java.util.List;

/** A whole animation with everything filled in, ready to play. {@code beats} are the named moments. */
public record Timeline(String name, int length, List<Lane> lanes, List<Burst> bursts, List<Noise> noises, List<Beat> beats) {
    public record Beat(int at, String name) { }

    /** How many blocks in front of it someone should stand to see all of it: 3 for small ones, up to 16. */
    public double distance() {
        double far = 3;
        for (var lane : lanes) for (int tick : lane.keys()) {
            if (tick < lane.from() || tick >= lane.until() || lane.shown(tick) == null) continue;
            var pose = lane.exact(tick);
            // Eyes are 1.62 blocks up, and see about 35 degrees up and down and 45 to each side.
            // A letter is a lot smaller than a block of the same size.
            double part = lane.text() ? .1 : .5, high = Math.abs(pose.at().y() - 1.62) + Math.min(4, pose.size().y() * part), wide = Math.abs(pose.at().x()) + Math.min(4, pose.size().x() * part);
            far = Math.max(far, Math.max(pose.at().z() + 1.5, pose.at().z() + Math.max(high / .8, wide)));
        }
        return Math.min(16, Math.ceil(far * 2) / 2);
    }
}
