package onimaru.demo;

import onimaru.command.Arg;
import onimaru.command.Command;
import onimaru.menu.Details;
import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Every command of the demo. */
public final class DemoCommands {
    private final Function<Viewer, Shop> shops;
    private final TextureMenus textures;
    /** Runs something after a while. */
    private final BiConsumer<Duration, Runnable> later;

    public DemoCommands(Function<Viewer, Shop> shops, TextureMenus textures, BiConsumer<Duration, Runnable> later) { this.shops = shops; this.textures = textures; this.later = later; }

    public List<Command> all(Screen sounds, Screen messages, Screen screen, Screen animations) {
        return List.of(
            Command.of("shop", "Open the shop.").runs(c -> c.open(new ShopMenus(shops.apply(c.viewer()), textures).main())),
            Command.of("sell", "Sell your own items.").runs(c -> c.open(new ShopMenus(shops.apply(c.viewer()), textures).sell())),
            Command.of("items", "Get items with custom textures.").permission("onimarudemo.items").opens(textures.main()),
            Command.of("heads", "Get heads with their own skins.").permission("onimarudemo.heads").opens(HeadMenus.main()),
            Command.of("sounds", "Listen to every menu sound.").permission("onimarudemo.sounds").opens(sounds),
            Command.of("messages", "Try every kind of message.").permission("onimarudemo.messages").opens(messages),
            Command.of("screen", "Try the sidebar and boss bars.").opens(screen),
            Command.of("animations", "Watch the example animations.").opens(animations),
            buy(), coins(), remind());
    }

    Command buy() {
        var items = new LinkedHashMap<String, Shop.Item>();
        for (var section : Shop.SECTIONS) for (var item : section.items()) items.putIfAbsent(item.id(), item);
        var what = Arg.choice("item", items.values(), Shop.Item::name);
        var amount = Arg.whole("amount", 1, 2_304);
        return Command.of("buy", "Buy something without opening the shop.").with(what).maybe(amount).runs(c -> {
            var shop = shops.apply(c.viewer());
            var item = c.get(what);
            int many = c.find(amount).orElse(1);
            double price = item.buy() * many;
            if (price > shop.balance()) c.deny(Text.of(Job.DANGER, "You need " + Details.dollars(price - shop.balance()) + " more to buy that."));
            else if (!shop.buy(item, many)) c.deny(Text.of(Job.DANGER, "Make some room in your inventory first."));
            else c.success(Text.of(Job.LABEL, "You bought ").plus(Text.name(many + "x " + item.name(), Shade.AQUA)).plus(Job.LABEL, " for ").plus(Job.MONEY, Details.dollars(price)).plus(Job.LABEL, "."));
        });
    }

    Command coins() {
        var who = Arg.player("player");
        var amount = Arg.money("amount", 1, 1_000_000);
        return Command.of("coins", "Everything about your money.").aliases("balance")
            .sub(Command.of("show", "See how much you have.").runs(c -> c.viewer().tell(Text.of(Job.LABEL, "You have ").plus(Job.MONEY, Details.dollars(shops.apply(c.viewer()).balance())).plus(Job.LABEL, "."))))
            .sub(Command.of("top", "See who has the most.").runs(c -> {
                var lines = new ArrayList<Text>();
                c.players().stream().sorted(Comparator.comparingDouble((Viewer v) -> shops.apply(v).balance()).reversed()).limit(10)
                    .forEach(v -> lines.add(Text.of(Job.QUIET, lines.size() + 1 + ". ").plus(Text.name(v.name(), Shade.AQUA)).plus(Job.LABEL, "  ").plus(Job.MONEY, Details.dollars(shops.apply(v).balance()))));
                c.viewer().tell(Text.of(Job.LABEL, "The richest players online:"), lines);
            }))
            .sub(Command.of("give", "Give someone money.").permission("onimarudemo.give").with(who, amount).runs(c -> {
                shops.apply(c.get(who)).give(c.get(amount));
                c.success(Text.of(Job.LABEL, "You gave ").plus(Text.name(c.get(who).name(), Shade.AQUA)).plus(Job.LABEL, " ").plus(Job.MONEY, Details.dollars(c.get(amount))).plus(Job.LABEL, "."));
            }));
    }

    Command remind() {
        var time = Arg.time("time", Duration.ofDays(1));
        var message = Arg.text("message");
        return Command.of("remind", "Remind yourself of something.").with(time, message).runs(c -> {
            var me = c.viewer();
            var words = c.get(message);
            later.accept(c.get(time), () -> { me.tell(Text.of(Job.LABEL, "Reminder: ").plus(Job.VALUE, words)); me.play(Cue.ASK); });
            c.success(Text.of(Job.LABEL, "You'll hear about it in ").plus(Job.VALUE, Details.time(c.get(time))).plus(Job.LABEL, "."));
        });
    }
}
