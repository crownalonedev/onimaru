---
name: player-input
description: Use when players of an Onimaru plugin type something outside a command, such as a name, price, amount or search in a text box, sign, anvil or chat, or put their own items into a menu, such as a sell box, trade, repair, upgrade, deposit or trash menu.
---

# Text boxes and item slots

`Ask` opens the game's own text box. `Menu.put` is a menu with open slots for the player's items. Onimaru brings the player back to their menu, explains mistakes, and returns items when the menu closes, they leave or the server stops. When they die, the items drop with the rest. So never write a chat listener, a sign or an anvil for typing, and never an `InventoryClickEvent` or `InventoryCloseEvent` listener for items.

## Typing something

```java
.onClick("to rename", c -> c.ask(Ask.of("Rename Home", Shade.ORANGE, Arg.text("name"))
    .about("Your friends see this name.").start(home.name()).most(20).button("Rename")
    .check((v, name) -> homes.has(v.id(), name) ? "You already have a home called " + name + "." : null)
    .then((v, name) -> {
        homes.rename(v.id(), home, name);
        v.success(Text.of(Job.LABEL, "Your home is now called ").plus(Text.name(name, Shade.ORANGE)).plus(Job.LABEL, "."));
    })))
```

- `Arg` is the same one commands use: `Arg.whole("amount", 1, 64)`, `Arg.money`, `Arg.time`, `Arg.choice`, `Arg.player`, `Arg.text`. Its name is the label of the box, and wrong answers get its clear errors. The box then opens again with what they typed still in it.
- `check` returns what's wrong with an answer that `Arg` can't know as a `String`, or null. A `Template` from the config gives one with `.fill(…).plain()`.
- After `then`, the menu they came from opens again and shows the new value. To go somewhere else, `v.open(screen)` in `then`; to end there, `v.close()`. A search is `then((v, words) -> v.open(results(words)))`.
- Cancel and Escape go back by themselves. `.cancel(v -> …)` is only for something extra.
- `most` is 32 letters unless you say otherwise, and 256 at the highest. An empty answer is never accepted, and spaces around it, new lines, color codes and invisible letters are already taken out.
- `viewer.ask(…)` works outside menus too, such as in a command.
- Players only find what they can see. Give typing its own button that says so, such as "Rename", and don't hide it behind a click on a picture. `.amount(…)` on a confirm menu already has a "Type an Amount" button.
- Time went by while they typed, so check money, permission and whether the thing still exists again in `then`.

## Putting items in

```java
public Screen sell() {
    return viewer -> {
        var things = viewer.things();                                            // what is in the slots now
        var menu = Menu.put("Sell Items", Shade.GREEN).slots(21)
            .only(Thing::plain, "Named, enchanted and damaged items can't be sold.")
            .only(t -> prices.has(t.icon()), "The shop doesn't buy that.")
            .cancel("You get your items back.", c -> c.open(main()));
        if (things.isEmpty()) menu.blocked("Nothing to Sell", d -> d.about("Put items in the empty slots first."));
        else menu.confirm("Sell Everything", d -> d.value("Items", count(things)).money("You get", prices.of(things)), "to sell", c -> {
            double paid = prices.of(c.take());                                   // from here on the items are yours
            bank.give(c.viewer().id(), paid);
            c.success(Text.of(Job.LABEL, "You sold your items for ").plus(Job.MONEY, Details.dollars(paid)).plus(Job.LABEL, "."));
            c.refresh();
        });
        return menu.build();
    };
}
```

The screen is drawn again after every item that goes in or out, so `confirm` or `blocked` always fits what's there.

- **Check first, then take, then count what `c.take()` returns**, never what was drawn: they may have changed it a moment ago. When something isn't possible, such as too little money, leave the items in their slots: `c.deny(…)` and return.
- **If you can't go through with it after all, `c.viewer().give(things)`** puts it back in their inventory, with what doesn't fit at their feet. Without `take()` you needn't return anything. If your code crashes after `take()` and before `give`, Onimaru gives everything back. So add money to a player as the last step. When they pay for something, check `viewer.fits(thing)` first, then charge, then `give`: `fits` is false when there is no room or the server doesn't have the item.
- `only` says who may enter, one reason each, checked in order. `Thing.plain()` is false for anything named, enchanted, damaged or otherwise special; without that rule, someone will sell their best sword as a normal one.
- `slots` is 1 to 7, 14 or 21. One for an upgrade, 21 for a sell box. A slot holds a whole stack; for a single item add `.only(t -> t.amount() == 1, "One item at a time.")`.
- A `Thing` has `icon()`, `amount()`, `name()`, `plain()` and `wear()`, from 0 for new to 1 for about to break. `Thing.of("diamond", 5)` makes normal items.
- **Changing an item needs no server code.** `give(thing.worn(0))` returns it repaired, `thing.named("Moon")` renamed and `thing.count(5)` with another amount; its enchantments and everything else stay. For a repair menu, `.only(t -> t.wear() > 0, "That isn't damaged.")` and a price from `wear()`.
- For anything more, such as enchanting, `thing.as(ItemStack.class)` is the real item in server code: change it after `take()` and `give(thing)`. It throws in tests, so keep it behind a small interface of yours.
- `.header(button)` and `.live()` work as in other menus.

## Asking about an item they put in

For a price, a new name or an amount. Ask first, and take the items in `then`. A renaming menu that costs money: `if (v.things().isEmpty()) return; if (!bank.pay(v.id(), price)) { v.deny(…); return; } v.give(v.take().getFirst().named(name));`

```java
.confirm("Set Price", d -> …, "to set a price", c -> c.ask(Ask.of("Auction", Shade.RED, Arg.money("price", 1, 1_000_000)).button("Put Up")
    .then((v, price) -> auctions.add(v.id(), v.take(), price))))
```

While they type, Onimaru keeps the items: `v.things()` shows them in `check` and `then`, a second `v.ask(…)` in `then` keeps them waiting, cancel puts them back in their slots, and leaving, dying or a stopping server is handled as with an open menu. After `then`, items nobody took are back in the menu. Taking them before `ask` is an error, because your code would be holding them when the player leaves.

## Test and look

```java
player.open(menus.sell());
player.put(Thing.of("diamond", 32)).put(Thing.of("stick", 1)).put(Thing.of("diamond_sword", 1).named("Moonlight"));
assertEquals("Named, enchanted and damaged items can't be sold.", player.actionBars().getLast());        // .worn(.5) makes a damaged one
studio.shoot("sell", player, "Sell Everything");
player.click("Sell Everything");
player.put(Thing.of("diamond", 5)).click("Cancel");
assertEquals(5, player.given().getLast().amount());                              // everything refused, returned or given

player.put(Thing.of("diamond", 1)).leave();                                      // quits: it comes back

player.click("Home");
studio.shootAsk("rename", player);
player.answer("Taken");
assertEquals("You already have a home called Taken.", player.mistake());
studio.shootAsk("rename-wrong", player);
player.answer("Castle");                                                         // or player.cancelAsk()
assertEquals("Castle", player.buttons().getFirst());
```

Test an empty menu, a refused item, closing with items in it, a wrong answer and cancel. Look at the pictures of the empty and the filled menu, and of the box with a mistake.
