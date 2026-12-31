package onimaru.message;

import onimaru.hud.Bar;
import onimaru.hud.Countdown;
import onimaru.hud.Sidebar;
import onimaru.menu.Viewer;
import onimaru.sound.Cue;
import onimaru.sound.Sound;
import onimaru.text.Text;

import java.time.Duration;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/** One player, or many: anyone who can be told something. */
public interface Receiver {
    /** A line in chat, behind the plugin's tag if it has one. */
    void tell(Text message);
    /** A line in chat with more lines under it that belong to it, such as a top ten. */
    void tell(Text message, List<Text> under);
    /** Big words in the middle of the screen. */
    void title(Title title);
    /** One line above the hotbar, for about three seconds. */
    void actionBar(Text line);
    /** One line above the hotbar for this long, or until another one replaces it. */
    void actionBar(Text line, Duration time);
    /** A block in chat that stands out, for news that matters to everyone who gets it. */
    void announce(Announcement news);

    /**
     * Shows the box on the right side of the screen, and draws it again every second. It gets the player it's for, and null hides it.
     * The one for {@code onimaru.everyone()} is also for players who join later. One for a single player or a team replaces it for them, until they leave the server.
     */
    void sidebar(Function<Viewer, Sidebar> view);
    /** Takes away what {@link #sidebar} gave them. Players and teams go back to the one for everyone. */
    void clearSidebar();

    /**
     * Shows a boss bar, and draws it again every second. It gets the player it's for, and null hides it.
     * The id is a name of your own: the same one changes the bar that's already there. As with the sidebar, the ones for everyone also reach players who join later, and one for a single player or a team is gone when they leave.
     */
    void bar(String id, Function<Viewer, Bar> view);
    /** Shows a boss bar that stays as it is, until the same id gets another one. */
    default void bar(String id, Bar bar) { bar(id, v -> bar); }
    void hideBar(String id);
    /**
     * Shows a boss bar that empties until the time is up, ticks for the last three seconds, goes away and then runs {@code done}.
     * The bar gets the time that's left. The same id for the same players stops the one before it.
     */
    default Countdown countdown(String id, Duration time, Function<Duration, Bar> bar, Runnable done) { return countdown(id, time, (v, left) -> bar.apply(left), done); }
    /** The same with a bar that differs for each player. Null hides it for that one, while the time goes on. */
    Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done);
    /** Draws the sidebar and the boss bars again now, for a number that just changed. Without this they follow within a second. */
    void redraw();

    /** Plays the plugin's sound for this, to these players only. */
    void play(Cue cue);
    /** Plays a sound of your own, to these players only. */
    void play(Sound sound);

    /** Needs an answer: says it, usually with buttons, and plays a sound so it isn't missed. */
    default void ask(Text question) { tell(question); play(Cue.ASK); }
    /** It worked: says so and plays the happy sound. */
    default void success(Text message) { tell(message); play(Cue.SUCCESS); }
    /** It didn't work: says why and plays the sound for that. */
    default void deny(Text message) { tell(message); play(Cue.DENY); }
}
