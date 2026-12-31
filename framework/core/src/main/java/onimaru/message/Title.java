package onimaru.message;

import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.time.Duration;

/** Big words in the middle of the screen, with a smaller line below. {@code cue} is null for no sound. */
public record Title(Text words, Text under, Duration stay, Cue cue) {
    /** A few words, such as {@code Title.of("Level Up", Shade.GREEN)}. */
    public static Title of(String words, Shade shade) { return new Title(Text.name(words, shade), null, Duration.ofMillis(2500), null); }

    public Title under(Text line) { return new Title(words, line, stay, cue); }
    public Title under(String line) { return under(Text.of(Job.VALUE, line)); }
    /** How long it stays, without the half second it takes to fade. */
    public Title stay(Duration time) { return new Title(words, under, time, cue); }
    public Title sound(Cue cue) { return new Title(words, under, stay, cue); }
}
