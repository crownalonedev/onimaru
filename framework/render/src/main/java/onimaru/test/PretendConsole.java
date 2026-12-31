package onimaru.test;

import onimaru.command.Caller;
import onimaru.command.Command;
import onimaru.hud.Bar;
import onimaru.hud.Countdown;
import onimaru.hud.Sidebar;
import onimaru.menu.Viewer;
import onimaru.message.Announcement;
import onimaru.message.Receiver;
import onimaru.message.Title;
import onimaru.sound.Cue;
import onimaru.sound.Sound;
import onimaru.text.Text;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The server's console for tests: it may do everything, but isn't a player. */
public final class PretendConsole implements Caller, Receiver {
    private final List<PretendPlayer> online = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();

    public PretendConsole online(PretendPlayer... players) { online.addAll(List.of(players)); return this; }
    /** Types a command, written with the / like a player's. */
    public PretendConsole type(Command command, String line) { command.run(this, PretendPlayer.check(command, line)); return this; }
    /** Everything it was told, oldest first. */
    public List<String> messages() { return List.copyOf(messages); }

    @Override public Receiver receiver() { return this; }
    @Override public Viewer viewer() { return null; }
    @Override public boolean may(String permission) { return true; }
    @Override public List<Viewer> players() { return List.copyOf(online); }
    @Override public void tell(Text message) { tell(message, List.of()); }
    @Override public void tell(Text message, List<Text> under) { messages.add(Stream.concat(Stream.of(message), under.stream()).map(Text::plain).collect(Collectors.joining("\n"))); }
    @Override public void title(Title title) { tell(title.words(), title.under() == null ? List.of() : List.of(title.under())); }
    @Override public void actionBar(Text line) { tell(line); }
    @Override public void actionBar(Text line, Duration time) { tell(line); }
    @Override public void announce(Announcement news) { messages.add(news.lines().stream().map(l -> l.plain().strip()).filter(l -> !l.isEmpty()).collect(Collectors.joining("\n"))); }
    @Override public void sidebar(Function<Viewer, Sidebar> view) { }
    @Override public void clearSidebar() { }
    @Override public void bar(String id, Function<Viewer, Bar> view) { }
    @Override public void hideBar(String id) { }
    @Override public void redraw() { }
    @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) { throw new AssertionError("The console has no screen for a countdown. Start it for everyone or for a player."); }
    @Override public void play(Cue cue) { }
    @Override public void play(Sound sound) { }
}
