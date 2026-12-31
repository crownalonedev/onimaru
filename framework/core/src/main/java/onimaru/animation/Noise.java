package onimaru.animation;

/** A sound at a place. */
public record Noise(int at, String type, double volume, double pitch, Point position) {
    Noise later(int ticks) { return new Noise(at + ticks, type, volume, pitch, position); }
}
