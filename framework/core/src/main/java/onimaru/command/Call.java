package onimaru.command;

import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.message.Receiver;
import onimaru.sound.Cue;
import onimaru.text.Text;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One use of a command, with everything typed already checked. */
public final class Call {
    private final Caller caller;
    private final Map<Arg<?>, Object> values;

    Call(Caller caller, Map<Arg<?>, Object> values) { this.caller = caller; this.values = values; }

    /** The player who typed it. */
    public Viewer viewer() {
        if (caller.viewer() == null) throw new IllegalStateException("The console used this command. Check fromConsole() first.");
        return caller.viewer();
    }
    /** Only possible for commands with {@code .console()}. */
    public boolean fromConsole() { return caller.viewer() == null; }
    /** Whoever typed it, to answer. */
    public Receiver caller() { return caller.receiver(); }
    /** The players online that the caller can see, with the caller too. */
    public List<Viewer> players() { return caller.players(); }
    public boolean may(String permission) { return caller.may(permission); }

    /** What was typed for this. */
    public <T> T get(Arg<T> arg) { return find(arg).orElseThrow(() -> new IllegalStateException("Nothing was typed for <" + arg.name() + ">. Use find(...) for what comes from maybe(...)."));}
    /** The same for something that may be left out. */
    @SuppressWarnings("unchecked")
    public <T> Optional<T> find(Arg<T> arg) { return Optional.ofNullable((T) values.get(arg)); }

    /** It worked: says so and plays the happy sound. */
    public void success(Text message) { caller().success(message); }
    /** It didn't work: says why and plays the sound for that. */
    public void deny(Text message) { caller().deny(message); }
    /** Opens a menu, with the opening sound. */
    public void open(Screen screen) { viewer().open(screen); viewer().play(Cue.OPEN); }
    public <T> T as(Class<T> type) { return viewer().as(type); }
}
