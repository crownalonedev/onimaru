package onimaru.paper;

import onimaru.animation.Ending;
import onimaru.animation.Run;

/** An animation that's playing. It ends by itself, so this is only for changing it on the way. */
public final class Playback {
    private final Run run;

    Playback(Run run) { this.run = run; }

    /** The name of its file. */
    public String name() { return run.timeline().name(); }
    public boolean playing() { return run.ending() == null; }
    /** The tick it's at, out of {@link #length()}. */
    public int tick() { return (int) Math.min(length(), run.now()); }
    public int length() { return run.timeline().length(); }
    public boolean paused() { return run.paused(); }
    public double speed() { return run.speed(); }

    /** Holds everything where it is. */
    public void pause() { run.pause(); }
    public void resume() { run.resume(); }
    /** 0.25 is four times as slow. */
    public void speed(double speed) { run.speed(speed); }
    /** Goes to a tick at once, without the particles and sounds before it. */
    public void jump(int tick) { run.jump(tick); }
    /** Takes everything away now. */
    public void cancel() { run.stop(Ending.CANCELED); }
}
