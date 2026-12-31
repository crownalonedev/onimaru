package com.example.kits;

import onimaru.menu.Button;
import onimaru.menu.Click;
import onimaru.menu.Details;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.text.Shade;
import onimaru.text.Text;

/** Every menu of this plugin. */
public final class Menus {
    private final KitShop shop;

    public Menus(KitShop shop) { this.shop = shop; }

    public Screen main() {
        return viewer -> Menu.main("Kits").live().header(balance(viewer)).items(shop.settings().kits().keySet(), name -> kit(viewer, name)).build();
    }

    private Button balance(Viewer viewer) {
        return Button.of("sunflower").name("Your Balance", Shade.GREEN).details(d -> d.money("Balance", shop.balance(viewer.id())));
    }

    private Button kit(Viewer viewer, String name) {
        var kit = shop.kit(name);
        var problems = shop.problems(viewer.id(), name);
        var button = Button.of(problems.isEmpty() ? kit.icon().shiny() : kit.icon()).name(name, kit.color()).details(d -> {
            d.about(kit.about());
            if (kit.free()) d.good("Price", "Free"); else d.money("Price", kit.price());
            d.value("Cooldown", Details.time(kit.cooldown()));
            if (problems.isEmpty()) d.good("Status", "Ready");
            problems.forEach(p -> d.bad(p.label(), p.value()));
        });
        if (!problems.isEmpty()) return button;
        return kit.free() ? button.onClick("to take it", c -> take(c, name)) : button.onClick("to buy", c -> c.open(buy(name)));
    }

    public Screen buy(String name) {
        return viewer -> {
            var kit = shop.kit(name);
            if (kit == null) return main().draw(viewer);                // the owner took it out while this was open
            var problems = shop.problemsNow(viewer.id(), name);
            var menu = Menu.confirm("Buy", name, kit.color()).live().header(balance(viewer))
                .item(Button.of(kit.icon()).name(name, kit.color()).details(d -> {
                    d.heading("Inside");
                    kit.contents().forEach((item, amount) -> d.value(item.title(), amount));
                }))
                .cancel("Keep your money.", c -> c.open(main()));
            if (!problems.isEmpty()) return menu.blocked("Can't Buy Yet", d -> problems.forEach(p -> d.bad(p.label(), p.value()))).build();
            return menu.confirm("Buy Kit", d -> d.money("Price", kit.price())
                .value("Left after", Details.dollars(shop.balance(viewer.id()) - kit.price()))
                .value("Cooldown", Details.time(kit.cooldown())), "to buy", c -> take(c, name)).build();
        };
    }

    private void take(Click click, String name) {
        var kit = shop.kit(name);
        var words = shop.settings().messages();
        var problems = shop.take(click.viewer().id(), name);
        if (!problems.isEmpty()) {
            var first = problems.getFirst();
            click.deny(words.denied().fill("kit", name, "why", first.label() + ": " + first.value()));
            click.refresh();
            return;
        }
        var shown = Text.name(name, kit.color());
        click.success(kit.free() ? words.got().fill("kit", shown) : words.bought().fill("kit", shown, "price", Details.dollars(kit.price())));
        click.open(main());
    }
}
