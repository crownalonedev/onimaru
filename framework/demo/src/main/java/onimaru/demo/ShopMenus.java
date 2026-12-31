package onimaru.demo;

import onimaru.demo.Shop.Item;
import onimaru.demo.Shop.Section;
import onimaru.menu.Button;
import onimaru.menu.Click;
import onimaru.menu.Icon;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Thing;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.TreeMap;

import static onimaru.menu.Details.dollars;

/** The whole shop: a main menu, one list per category, and a screen to confirm a purchase. */
public final class ShopMenus {
    /** A whole inventory. */
    private static final int MOST = 2_304;
    private final Shop shop;
    private final TextureMenus textures;

    public ShopMenus(Shop shop, TextureMenus textures) { this.shop = shop; this.textures = textures; }

    public Screen main() {
        return viewer -> {
            var menu = Menu.main("Server Shop").header(wallet()).items(Shop.SECTIONS, s -> Button.of(s.category().icon())
            .name(s.category().name(), s.category().shade())
            .details(d -> {
                d.about(s.category().about()).heading("Top Sellers");
                s.topSellers().forEach(i -> d.money(i.name(), i.buy()));
            })
            .onClick("to browse", c -> c.open(list(s)))).action(sellItems());
            if (textures.any() && viewer.may("onimarudemo.items")) menu.item(Button.of("amethyst_shard").name("Custom Items", Shade.PINK).details(d -> d.about("Items with their own textures.")).onClick("to browse", c -> c.open(textures.main())));
            if (viewer.may("onimarudemo.heads")) menu.item(Button.of(HeadMenus.HEADS.getFirst().icon()).name("Player Heads", Shade.GREEN).details(d -> d.about("Heads with their own skins, and yours.")).onClick("to browse", c -> c.open(HeadMenus.main())));
            return menu.build();
        };
    }

    private Button sellItems() { return Button.of("emerald").name("Sell Items", Shade.GREEN).details(d -> d.about("Put in your items and see what you get.")).onClick("to sell", c -> c.open(sell())); }

    /** Players put their own items in here. */
    public Screen sell() {
        return viewer -> {
            var things = viewer.things();
            var menu = Menu.put("Sell Items", Shade.GREEN).header(wallet())
                .only(Thing::plain, "Named, enchanted and damaged items can't be sold.")
                .only(t -> Shop.find(t).isPresent(), "The shop doesn't buy that.")
                .cancel("You get your items back.", c -> c.open(main()));
            if (things.isEmpty()) menu.blocked("Nothing to Sell", d -> d.about("Put items in the empty slots first."));
            else menu.confirm("Sell Everything", d -> {
                var amounts = new TreeMap<String, Integer>();
                things.forEach(t -> amounts.merge(Shop.find(t).orElseThrow().name(), t.amount(), Integer::sum));
                d.about("Check the details first.").heading("Summary");
                amounts.entrySet().stream().limit(5).forEach(e -> d.value(e.getKey(), e.getValue() + "x"));
                if (amounts.size() > 5) d.value("Other items", amounts.size() - 5);
                d.money("You get", Shop.worth(things));
            }, "to sell", c -> {
                double paid = Shop.worth(c.take());
                shop.give(paid);
                c.success(Text.of(Job.LABEL, "You sold your items for ").plus(Job.MONEY, dollars(paid)).plus(Job.LABEL, "."));
                c.refresh();
            });
            return menu.build();
        };
    }

    public Screen list(Section section) {
        var category = section.category();
        return viewer -> Menu.list(category, "Shop").back(main()).action(sellItems()).items(section.items(), item -> Button.of(item.icon())
            .name(item.name(), category.shade())
            .details(d -> d.under(category.name()).money("Buy", item.buy()).money("Sell", item.sell()).value("You own", shop.owned(item)))
            .onLeft("to buy", c -> c.open(buy(section, item, 16)))
            .onRight("to sell", c -> sell(c, item, 1))
            .onShift("to sell all", c -> sell(c, item, shop.owned(item)))).build();
    }

    public Screen buy(Section section, Item item, int amount) {
        double total = item.buy() * amount;
        var shade = section.category().shade();
        return viewer -> {
            double left = shop.balance() - total;
            var menu = Menu.confirm("Buy", item.name(), shade).header(wallet())
                .item(Button.of(item.icon().count(Math.min(64, amount))).name(item.name(), shade).details(d -> d.under(section.category().name()).value("Amount", amount).money("Price each", item.buy())))
                .amount(amount, MOST, (c, next) -> c.open(buy(section, item, next)))
                .cancel("Nothing will be bought.", c -> c.open(list(section)));
            if (left < 0) menu.blocked("Not Enough Money", d -> d.about("Sell something or buy fewer.").money("Total", total).value("You need", dollars(-left) + " more"));
            else if (!shop.fits(item, amount)) menu.blocked("Inventory Full", d -> d.about("Make some room or buy fewer."));
            else menu.confirm("Confirm Purchase", d -> d.about("Check the details first.").heading("Summary").value("Item", amount + "x " + item.name()).money("Total", total).value("Balance after", dollars(left)), "to buy", c -> {
                if (shop.buy(item, amount)) c.success(Text.of(Job.LABEL, "You bought ").plus(Job.VALUE, amount + "x " + item.name()).plus(Job.LABEL, " for ").plus(Job.MONEY, dollars(total)));
                else c.deny(Text.of(Job.DANGER, "That didn't work. Check your money and your inventory."));
                c.open(list(section));
            });
            return menu.build();
        };
    }

    private void sell(Click click, Item item, int amount) {
        int sold = shop.sell(item, amount);
        if (sold == 0) { click.deny(Text.of(Job.DANGER, "You don't have any " + item.name() + " to sell.")); return; }
        click.success(Text.of(Job.LABEL, "You sold ").plus(Job.VALUE, sold + "x " + item.name()).plus(Job.LABEL, " for ").plus(Job.MONEY, dollars(sold * item.sell())));
        click.refresh();
    }

    private Button wallet() {
        return Button.of(Icon.of("sunflower")).name("Your Balance", Shade.GREEN).details(d -> d.about("What you can spend.").value("Balance", dollars(shop.balance())));
    }
}
