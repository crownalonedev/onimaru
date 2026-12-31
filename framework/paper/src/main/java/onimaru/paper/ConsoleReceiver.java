package onimaru.paper;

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
import org.bukkit.command.CommandSender;

import java.time.Duration;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/** The console: it can read, but has no screen and no speakers. */
record ConsoleReceiver(Onimaru onimaru, CommandSender sender) implements Receiver {
    @Override public void tell(Text message) { tell(message, List.of()); }
    @Override public void tell(Text message, List<Text> under) { sender.sendMessage(onimaru.items().block(message, under)); }
    @Override public void title(Title title) { tell(title.words(), title.under() == null ? List.of() : List.of(title.under())); }
    @Override public void actionBar(Text line) { tell(line); }
    @Override public void actionBar(Text line, Duration time) { tell(line); }
    @Override public void announce(Announcement news) { sender.sendMessage(onimaru.items().lines(news.lines())); }
    @Override public void sidebar(Function<Viewer, Sidebar> view) { }
    @Override public void clearSidebar() { }
    @Override public void bar(String id, Function<Viewer, Bar> view) { }
    @Override public void hideBar(String id) { }
    @Override public void redraw() { }
    /** The time passes without a bar, so what should happen at the end still does. */
    @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) { return onimaru.overlay().countdown(this, List.of("console", id), id, time, bar, done); }
    @Override public void play(Cue cue) { }
    @Override public void play(Sound sound) { }
}
