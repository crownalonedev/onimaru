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
import java.util.Map;
import java.util.function.Supplier;

/** Every item with its own texture on this server. */
public final class TextureMenus {
    private static final Map<String, String> PLUGINS = Map.of("nexo", "Nexo", "itemsadder", "ItemsAdder", "oraxen", "Oraxen");
    /** Asked again every time, because those plugins load their items late and can reload them. */
    private final Supplier<List<Icon>> items;

    public TextureMenus(Supplier<List<Icon>> items) { this.items = items; }

    public boolean any() { return !items.get().isEmpty(); }

    public Screen main() {
        return viewer -> Menu.main("Custom Items").items(items.get(), i -> Button.of(i).name(i.title(), Shade.PINK)
            .details(d -> d.under(i.id()).about("From " + PLUGINS.get(i.source()) + "."))
            .onClick("to get one", c -> {
                c.viewer().give(Thing.of(i.id(), 1));
                c.success(Text.of(Job.LABEL, "You got ").plus(Text.name(i.title(), Shade.PINK)).plus(Job.LABEL, "."));
            })).build();
    }
}
