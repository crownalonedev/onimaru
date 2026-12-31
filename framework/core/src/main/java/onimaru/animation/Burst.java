package onimaru.animation;

import onimaru.text.Color;

/** Some particles at once. {@code color} is only for {@code dust}, else null. */
public record Burst(int at, String type, Point position, int count, Point spread, double speed, Color color, double size) {
    Burst later(int ticks) { return new Burst(at + ticks, type, position, count, spread, speed, color, size); }
}
