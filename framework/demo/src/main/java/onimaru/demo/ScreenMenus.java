package onimaru.demo;

import onimaru.hud.Bar;
import onimaru.hud.Bar.Tint;
import onimaru.hud.Sidebar;
import onimaru.menu.Button;
import onimaru.menu.Click;
import onimaru.menu.Details;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.message.Title;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntSupplier;

/** The sidebar everyone sees, and a button for every kind of boss bar. */
public final class ScreenMenus {
    private static final int HEALTH = 200;
    private final Function<Viewer, Shop> shops;
    private final IntSupplier online;
    private final Set<UUID> hidden = new HashSet<>();
    private final Map<UUID, Integer> bosses = new HashMap<>();

    public ScreenMenus(Function<Viewer, Shop> shops, IntSupplier online) { this.shops = shops; this.online = online; }

    public Sidebar sidebar(Viewer viewer) {
        if (hidden.contains(viewer.id())) return null;
        return Sidebar.of("Onimaru", Shade.ORANGE)
            .heading("You", Shade.AQUA).value("Rank", Text.name("Samurai", Shade.RED)).money("Money", shops.apply(viewer).balance())
            .heading("Server", Shade.MAGENTA).value("Online", online.getAsInt())
            .foot("play.example.com");
    }

    /** For everyone, but only drawn for players who are fighting. That way it's still there after they leave and come back. */
    public Bar boss(Viewer viewer) {
        var left = bosses.get(viewer.id());
        return left == null ? null : Bar.of(Tint.RED, Text.name("Shogun", Shade.RED).plus(Job.VALUE, "  " + left + " of " + HEALTH + " health")).fill(left, HEALTH).parts(10);
    }

    public Screen main() {
        return v -> {
            boolean off = hidden.contains(v.id());
            var menu = Menu.main("Screen");
            menu.item(Button.of("oak_sign").name("Sidebar", Shade.ORANGE).details(d -> { d.about("The box on the right."); if (off) d.bad("Status", "Hidden"); else d.good("Status", "Shown"); })
                .onClick(off ? "to show" : "to hide", c -> { if (!hidden.remove(c.viewer().id())) hidden.add(c.viewer().id()); c.refresh(); }));
            menu.item(Button.of("clock").name("Countdown", Shade.AQUA).details(d -> d.about("Ten seconds, then something happens.")).onClick("to start", c -> { c.close(); race(c.viewer()); }));
            menu.item(Button.of("wither_skeleton_skull").name("Boss", Shade.RED).details(d -> d.about("Every click hits it once.")).onClick("to hit", this::hit));
            return menu.build();
        };
    }

    private static void race(Viewer v) {
        v.countdown("race", Duration.ofSeconds(10), left -> Bar.of(Tint.YELLOW, Text.of(Job.VALUE, "The race starts in ").plus(Text.name(Details.time(left), Shade.ORANGE))),
            () -> v.title(Title.of("Go", Shade.GREEN).sound(Cue.WIN)));
    }

    private void hit(Click c) {
        var v = c.viewer();
        int left = bosses.getOrDefault(v.id(), HEALTH) - 25;
        if (left > 0) bosses.put(v.id(), left); else bosses.remove(v.id());
        v.redraw();
        if (left <= 0) c.success(Text.of(Job.LABEL, "You defeated the ").plus(Text.name("Shogun", Shade.RED)).plus(Job.LABEL, "."));
    }
}
