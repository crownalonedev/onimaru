package onimaru.demo;

import onimaru.menu.Button;
import onimaru.menu.Icon;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Thing;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.List;

/** Heads with their own skins, and your own. */
public final class HeadMenus {
    record Head(String name, Shade shade, Icon icon) { }

    static final List<Head> HEADS = List.of(
        new Head("Present", Shade.GREEN, Icon.head("2e10ac999703c735bf7ba6da63f9842d415c5bde07a742f96f3060e11ccfa6c6")),
        new Head("Cake", Shade.PINK, Icon.head("ec241a597c285e104c271196d785db4cd0110a40c8f8e5d354c5644159567c9d")),
        new Head("Pumpkin", Shade.ORANGE, Icon.head("b162d72d8d576d9bbb81c9aedc690617416dedc95ccf17f794580ca674942a65")),
        new Head("Cactus", Shade.GREEN, Icon.head("40d4c8e90edef8cde2b89c7b1c65ba02ec3341bad115e00de2199105ff173d94")),
        new Head("TNT", Shade.RED, Icon.head("dc75cd6f9c713e9bf43fea963990d142fc0d252974ebe04b2d882166cbb6d294")),
        new Head("Chest", Shade.BROWN, Icon.head("758305e527fcf08525fdff07e4cd6e79774acdd426cc27327d45df8a5ff86419")),
        new Head("Melon", Shade.GREEN, Icon.head("8092d760c453625594662c9fc868152a01a1f6f8d6137fb868da5a95bbd1f58")),
        new Head("Apple", Shade.RED, Icon.head("85ee2debeff42d9a958428840680204179e23cbbdafd6040101503e1b8f55827")));

    private HeadMenus() { }

    public static Screen main() {
        return viewer -> Menu.main("Player Heads")
            .item(Button.of(Icon.head(viewer.id())).name("Your Head", Shade.AQUA).details(d -> d.about("With the skin you wear now."))
                .onClick("to get one", c -> { c.viewer().give(Thing.of(Icon.head(c.viewer().id()), 1)); c.success(Text.of(Job.LABEL, "You got your head.")); }))
            .items(HEADS, h -> Button.of(h.icon).name(h.name, h.shade).details(d -> d.about("A head with its own skin."))
                .onClick("to get one", c -> { c.viewer().give(Thing.of(h.icon, 1).named(h.name)); c.success(Text.of(Job.LABEL, "You got ").plus(Text.name(h.name, h.shade)).plus(Job.LABEL, ".")); })).build();
    }
}
