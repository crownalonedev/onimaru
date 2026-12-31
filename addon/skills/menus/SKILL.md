---
name: menus
description: Use when making, changing, restyling or fixing a menu, GUI, shop, kit selector, confirm screen or chest inventory in a plugin that uses Onimaru, or when an Onimaru style check fails.
---

# Onimaru menus

You choose what goes in a menu. Onimaru does the layout, colors, borders, page turning, close button and click hints. After each change, **look at the picture**: a passing test proves the rules, not that it looks good. It can't see icons that repeat, neighbors with colors too much alike, a locked thing that looks open, or a wrong number: that's your job.

## Example

```java
public Screen main() {
    return viewer -> Menu.main("Kits").live()                       // live: drawn again every second
        .header(Button.of("sunflower").name("Your Balance", Shade.GREEN)
            .details(d -> d.value("To spend", Details.dollars(bank.balance(viewer.id())))))
        .items(kits, kit -> {
            var wait = kits.wait(viewer.id(), kit);
            boolean ready = wait.isZero();
            var button = Button.of(ready ? kit.icon().shiny() : kit.icon()).name(kit.name(), kit.shade())
                .details(d -> {
                    d.about(kit.about()).money("Price", kit.price());
                    if (ready) d.good("Status", "Ready"); else d.bad("Ready in", Details.time(wait));
                });
            return ready ? button.onClick("to buy", c -> c.open(buy(kit))) : button;
        }).build();
}
```

A `Screen` runs again on every open and refresh, so read prices and balances inside it, never before it. `viewer.may("kits.vip")` checks a permission. A page holds 28 things and more pages appear by themselves; an empty list says "Nothing here yet" by itself.

## Reference

| Want | Write |
|---|---|
| First menu | `Menu.main(title)` |
| Things in a category | `Menu.list(Category.of(name, shade, icon, about), "Shop").back(main())` |
| Confirm | `Menu.confirm("Buy", "Diamond", shade).item(button).cancel("Keep your money.", c -> …).confirm("Buy Kit", d -> …, "to buy", c -> …)`; when they can't, `.blocked("Not Enough Money", d -> …)` instead of `.confirm` |
| Let players put in their own items, or type a name or amount | onimaru:player-input |
| Balance or countdown on either kind | `.header(button)`, `.live()` |
| Choose an amount | `.amount(now, most, (c, next) -> c.open(...))` on a confirm. It comes with a "Type an Amount" button that opens a text box |
| Something to do that isn't one of the things in the menu, such as "Sell Items" | `.action(button)` on a main or list menu puts it next to Close. Put it on every menu where players would look for it, and add a command such as `/sell`, or `.sub(Command.of("sell", "Sell your items.").opens(sell()))` under the plugin's own command when the server may have a `/sell` already. Don't hide it among the categories |
| Icon | `Icon.of("diamond").count(16).shiny()`. From Nexo, ItemsAdder or Oraxen, such as `nexo:ruby`: onimaru:custom-textures |
| Player head | `Icon.head(viewer.id())` is the head of a player with the skin they wear now, for profiles and lists of players. `Icon.head("…")` has its own skin: the "Value" that websites with heads give, or an address on textures.minecraft.net. Never invent one: use one the owner gave you or a normal item. `Thing.of(Icon.head("…"), 1)` gives a real one |
| Clicks | `onClick`, or `onLeft` + `onRight` + `onShift`. The words finish "Click …": `"to buy"` |
| Description | `about` (gray sentence), `under` (quiet line), `heading`, `value`, `money`, `good` (green), `bad` (red). The first line with a value adds a blank line and a "Details" heading unless you gave a `heading` |
| In a click | `c.success(text)` or `c.deny(text)` for how it went, `c.open(screen)`, `c.refresh()`, `c.close()`, `c.as(Player.class)`; `c.viewer().tell(text)` for anything else |
| Chat | `Text.of(Job.LABEL, "You bought ").plus(Job.VALUE, "a kit")`; a name in its color is `Text.name(name, shade)`; errors use `Job.DANGER`. Buttons in chat, titles, action bars and broadcasts: onimaru:messages |
| Colors | `Shade.` ORANGE BROWN PINK GRAY RED CYAN AQUA BLUE MAGENTA PURPLE SILVER WHITE GREEN |

Anything else: unzip the `-sources.jar` files under `libs/onimaru` into `build/`.

## What a good menu is

- **State shows before hovering.** What the player can take now shines, what they can't take yet (waiting, too expensive, not reached yet) keeps its icon without the shine, what they have no access to (locked, broken) is `gray_dye`, and what is done for good or for now (claimed, finished) is `lime_dye` with `good("Status", "Claimed")`. When everything is normally available, as with warps, nothing shines. Check in the picture that the shine is visible: it hardly shows on small pale icons such as `diamond`, `diamond_sword` and `emerald`, and well on bread, ingots, pickaxes, armor and blocks. When the owner picks the icons, the words must say it too. On items with custom textures it turns their colors purple, so in a shop of those leave it out and say it in words: `good("Status", "Ready")`.
- **Icons say what the thing is** and differ from their neighbors: a bow for Archer, not a third sword.
- **One shade per thing**, the same in its button, its title and its confirm screen. Neighbors get different shades, and these pairs look too alike to be neighbors: ORANGE and BROWN, RED and PINK, AQUA and CYAN, WHITE and SILVER.
- **Lists from the owner's own data** take shades in turn from a fixed array, by position.
- **Descriptions have at most 12 lines**, name, gaps and hints included, of about 40 letters each. A longer sentence becomes two calls of `about`. For longer contents, show the best three and then `value("Other things", 4)`, or open a second menu. When the list comes from the settings, count it in the code: an owner may add twenty.
- **The status comes last** under a `heading` of your own, and reads as part of it: "Reward" with "Status: Ready" under it works, "You Get" doesn't.
- **Every number has a label**, and every blocked button says what's missing: `bad("You need", "$300 more")`. A price of zero is `good("Price", "Free")`.
- **Money, loss or no way back gets a confirm.** Free and repeatable things don't.
- **Short names**: "Miner", not "The Mighty Miner Kit!!!". No symbols or small caps.

In the click, check everything again before any money moves: permission, cooldown, money, and room with `viewer.whyNot(things)`, which is null or a sentence for `c.deny(Text.of(Job.DANGER, why))`. The button may be a second old. Then save, charge and give, in that order (onimaru:saving). Show the same reasons on the confirm screen with `.blocked`, so nobody learns about a full inventory after paying. Clicks run on the main thread, one after another, so teleporting and giving items there is safe; call `c.close()` before a teleport.

## Sounds

Every button already has one: clicking, more, less, pages, back, close, opening, and a low one for a button that says no in red. Your part is `c.success(text)` when something was bought, claimed or saved, and `c.deny(text)` when it couldn't be. They send the message and play the sound together.

- The style is set once: `Onimaru.start(this).sounds(SoundSet.samurai())`. There are `soft()` (the default), `crystal()`, `samurai()` and `silent()`. Change one sound with `.with(Cue.SUCCESS, Sound.of("block.note_block.harp", .35, 1).then(2, "block.note_block.harp", .35, 1.5))`.
- `c.viewer().play(Sound.of(…))` replaces the click for one button. Save it for something special, such as a rare prize. Keep the volume at .4 or less.
- Never add `player.playSound` to a menu: players would hear two sounds, and theirs wouldn't follow the UI volume slider.

## Keep it light

- A screen with the same title and rows as the open one changes inside the open window, and only the changed slots are sent. So put what changes (amounts, balances, times) in buttons, never in the title.
- A screen is drawn again on every click, and every second with `.live()`. Read from memory there: never a database, a file or the web. Load those in the background when the player joins, and keep them.
- Use `.live()` only for menus with something that counts by itself. After a click that changed something, `c.refresh()` is enough.

## Look at it

Take a picture of each menu, and of one button per kind of state (ready, waiting, locked, too expensive):

```java
studio.shoot("main", player);                 // build/menus/main.png
studio.shoot("main-miner", player, "Miner");  // mouse on Miner
```

Open the PNGs with Read, and compare them with the list above. Fix and shoot again until nothing on the list is off. A failed style check names the button and the problem; fix the menu, never the check.
