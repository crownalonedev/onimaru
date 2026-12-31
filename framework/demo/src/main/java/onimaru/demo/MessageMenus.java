package onimaru.demo;

import onimaru.menu.Button;
import onimaru.menu.Click;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.message.Announcement;
import onimaru.message.Receiver;
import onimaru.message.Title;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/** One button for every kind of message, so they can be tried in the game. */
public final class MessageMenus {
    private record Sample(String name, String about, String icon, Shade shade, Consumer<Click> show) { }

    private final List<Sample> samples;

    public MessageMenus(Receiver everyone) {
        samples = List.of(
            new Sample("Success", "Something was bought.", "emerald", Shade.GREEN, c -> c.success(Text.of(Job.LABEL, "You bought ").plus(Text.name("16x Diamond", Shade.AQUA)).plus(Job.LABEL, " for ").plus(Job.MONEY, "$1,920").plus(Job.LABEL, "."))),
            new Sample("Not Possible", "Says why, in red.", "redstone", Shade.RED, c -> c.deny(Text.of(Job.DANGER, "You need $300 more to buy that."))),
            new Sample("Chat Buttons", "A duel request.", "iron_sword", Shade.AQUA, c -> duel(c)),
            new Sample("Links", "Words you can click.", "name_tag", Shade.BLUE, c -> links(c)),
            new Sample("Title", "Big words for big moments.", "firework_rocket", Shade.MAGENTA, c -> c.viewer().title(Title.of("Level Up", Shade.GREEN).under("You reached level 5").sound(Cue.WIN))),
            new Sample("Action Bar", "One line above your hotbar.", "clock", Shade.ORANGE, c -> c.viewer().actionBar(Text.of(Job.DANGER, "In combat. ").plus(Job.VALUE, "Don't leave the server."), Duration.ofSeconds(5))),
            new Sample("Announcement", "News for the whole server.", "bell", Shade.PINK, c -> everyone.announce(Announcement.of("Double Coins", Shade.ORANGE)
                .line("All shops pay double for the next hour.").buttons(shop()))));
    }

    public Screen main() {
        return viewer -> Menu.main("Messages").items(samples, s -> Button.of(s.icon).name(s.name, s.shade).details(d -> d.about(s.about))
            .onClick("to try", c -> { c.close(); s.show.accept(c); })).build();
    }

    private static Text shop() { return Text.button("Got It", Job.CONFIRM, "to say hi", v -> v.success(Text.of(Job.LABEL, "Enjoy the double coins."))); }

    private static void duel(Click c) {
        c.viewer().ask(Text.name("Alex", Shade.AQUA).plus(Job.LABEL, " wants to duel you.  ")
            .plus(Text.button("Accept", Job.CONFIRM, "to accept", v -> v.success(Text.of(Job.LABEL, "You accepted the duel."))))
            .plus(Job.LABEL, "  ").plus(Text.button("Deny", Job.DANGER, "to say no", v -> v.tell(Text.of(Job.LABEL, "You said no to the duel.")))));
    }

    private static void links(Click c) {
        c.viewer().tell(Text.of(Job.LABEL, "Address: ").plus(Text.of(Job.VALUE, "play.example.com").copies("play.example.com"))
            .plus(Job.LABEL, "  Rules: ").plus(Text.link("open them", "https://example.com/rules")));
    }
}
