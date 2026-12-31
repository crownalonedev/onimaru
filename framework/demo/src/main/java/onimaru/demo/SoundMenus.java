package onimaru.demo;

import onimaru.menu.Button;
import onimaru.menu.Category;
import onimaru.menu.Icon;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.sound.Cue;
import onimaru.sound.SoundSet;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Lets you hear every sound set and pick the one the demo uses. */
public final class SoundMenus {
    private record Style(Category category, SoundSet sounds) { }
    private record Sample(Cue cue, String name, String about, String icon, Shade shade) { }

    private static final List<Style> STYLES = List.of(
        new Style(Category.of("Soft", Shade.ORANGE, Icon.of("barrel"), "Wooden and warm."), SoundSet.soft()),
        new Style(Category.of("Crystal", Shade.PURPLE, Icon.of("amethyst_shard"), "Glassy bells."), SoundSet.crystal()),
        new Style(Category.of("Samurai", Shade.RED, Icon.of("iron_sword"), "Drums and plucked strings."), SoundSet.samurai()));
    private static final List<Sample> SAMPLES = List.of(
        new Sample(Cue.OPEN, "Open", "A menu opens.", "oak_door", Shade.ORANGE),
        new Sample(Cue.CLICK, "Click", "Any normal button.", "stone_button", Shade.SILVER),
        new Sample(Cue.MORE, "More", "The amount goes up.", "lime_dye", Shade.GREEN),
        new Sample(Cue.LESS, "Less", "The amount goes down.", "red_dye", Shade.RED),
        new Sample(Cue.PAGE, "Page", "Turning a page.", "book", Shade.BROWN),
        new Sample(Cue.BACK, "Back", "Going back a menu.", "arrow", Shade.WHITE),
        new Sample(Cue.CLOSE, "Close", "The menu closes.", "iron_door", Shade.GRAY),
        new Sample(Cue.SUCCESS, "Success", "Something was bought.", "emerald", Shade.CYAN),
        new Sample(Cue.DENY, "Not Possible", "You can't do that yet.", "redstone", Shade.PINK),
        new Sample(Cue.ANNOUNCE, "Announcement", "News for everyone.", "bell", Shade.ORANGE),
        new Sample(Cue.ASK, "Question", "Someone waits for you.", "writable_book", Shade.AQUA),
        new Sample(Cue.TICK, "Countdown", "One second less.", "clock", Shade.BROWN),
        new Sample(Cue.WIN, "Win", "A big moment.", "golden_helmet", Shade.GREEN));

    private final Supplier<SoundSet> now;
    private final Consumer<SoundSet> use;

    public SoundMenus(Supplier<SoundSet> now, Consumer<SoundSet> use) { this.now = now; this.use = use; }

    public Screen main() {
        return viewer -> Menu.main("Menu Sounds").items(STYLES, s -> {
            boolean on = now.get() == s.sounds;
            return Button.of(on ? s.category.icon().shiny() : s.category.icon()).name(s.category.name(), s.category.shade())
                .details(d -> { d.about(s.category.about()); if (on) d.good("Status", "In use"); })
                .onClick("to listen", c -> c.open(style(s)));
        }).build();
    }

    private Screen style(Style s) {
        return viewer -> {
            var menu = Menu.list(s.category, "Sounds").back(main()).items(SAMPLES, sample -> Button.of(sample.icon).name(sample.name, sample.shade)
                .details(d -> d.about(sample.about)).onClick("to listen", c -> c.viewer().play(s.sounds.sound(sample.cue))));
            if (now.get() == s.sounds) menu.item(Button.of(Icon.of("note_block").shiny()).name("In Use", Shade.GREEN).details(d -> d.about("The shop sounds like this.")));
            else menu.item(Button.of("note_block").name("Use This Style", Shade.GREEN).details(d -> d.about("Makes the shop sound like this.")).onClick("to use", c -> {
                use.accept(s.sounds);
                c.success(Text.of(Job.LABEL, "The shop now uses the ").plus(Text.name(s.category.name(), s.category.shade())).plus(Job.LABEL, " sounds."));
                c.refresh();
            }));
            return menu.build();
        };
    }
}
