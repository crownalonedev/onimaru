package onimaru.demo;

import onimaru.menu.Button;
import onimaru.menu.Category;
import onimaru.menu.Icon;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.text.Shade;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Plays the example animations right in front of you. */
public final class AnimationMenus {
    /** Plays one for a player, or for everyone nearby. */
    public interface Player { void play(Viewer viewer, String name, boolean everyone, double speed); }
    private record Show(String file, Category category) { }
    /** What someone picked last. */
    private static final class Picked { boolean everyone; boolean slow; }

    private static final List<Show> SHOWS = List.of(
        new Show("sunset_cut", Category.of("Sunset Cut", Shade.RED, Icon.of("redstone_block"), "One cut splits the sun. Stand in the open.")),
        new Show("crate", Category.of("Crate", Shade.ORANGE, Icon.of("gold_block"), "Rolls through prizes and lands on one.")),
        new Show("slice", Category.of("Slice", Shade.SILVER, Icon.of("iron_sword"), "A sword cuts a block in two.")),
        new Show("level_up", Category.of("Level Up", Shade.GREEN, Icon.of("nether_star"), "A star rises and tells your level.")));

    private final Player player;
    private final Map<UUID, Picked> picked = new HashMap<>();

    public AnimationMenus(Player player) { this.player = player; }

    public Screen main() {
        return viewer -> {
            var mine = viewer == null ? new Picked() : picked.computeIfAbsent(viewer.id(), id -> new Picked());
            return Menu.main("Animations").items(SHOWS, s -> Button.of(s.category.icon()).name(s.category.name(), s.category.shade())
                    .details(d -> d.about(s.category.about())).onClick("to play", c -> { c.close(); player.play(c.viewer(), s.file, mine.everyone, mine.slow ? .25 : 1); }))
                .item(Button.of("clock").name("Speed", Shade.AQUA).details(d -> d.about("Slow is good for a close look.").value("Speed", mine.slow ? "A quarter" : "Normal")).onClick("to change", c -> { mine.slow = !mine.slow; c.refresh(); }))
                .item(Button.of("ender_eye").name("Who Sees It", Shade.PURPLE).details(d -> d.about("Others can watch too.").value("Seen by", mine.everyone ? "Everyone nearby" : "Only you")).onClick("to change", c -> { mine.everyone = !mine.everyone; c.refresh(); }))
                .build();
        };
    }
}
