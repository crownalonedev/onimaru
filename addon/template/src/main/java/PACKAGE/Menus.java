package PACKAGE;

import onimaru.menu.Button;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

/** Every menu of this plugin. */
public final class Menus {
    public Screen main() {
        return viewer -> Menu.main("NAME")
            .item(Button.of("oak_sign").name("Say Hello", Shade.ORANGE)
                .details(d -> d.about("A first button to try.").heading("You").value("Name", viewer.name()))
                .onClick("to say hello", c -> c.viewer().tell(Text.of(Job.LABEL, "Hello, ").plus(Job.VALUE, viewer.name()).plus(Job.LABEL, "!"))))
            .build();
    }
}
