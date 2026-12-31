---
name: config
description: Use when an Onimaru plugin has values a server owner may want to change, such as prices, cooldowns, messages, colors, items or rewards, or needs a config.yml, settings, a reload command or translations, or uses getConfig() or saveDefaultConfig().
---

# Onimaru settings

A record says which settings there are, and one made in code holds the plugin's own values. Onimaru writes the file from it with comments, reads it, explains mistakes with their line, and adds new settings to old files without touching what the owner wrote. So write no YAML, and never use `getConfig()`.

## Example

```java
/** Everything in config.yml. */
@About("Settings of the Homes plugin. After a change, type /homes reload.")
public record Settings(
    @About("How many homes a player can have.") @Between(least = 1, most = 50) int most,
    @About("How long players wait between teleports. 0s is no wait.") Duration cooldown,
    @About("Homes players can buy. To make one, copy another and give it a new name.\nLeave out permission if everyone can buy it.") Map<String, Style> styles,
    @About("What players are told. Words like {home} are filled in.") Messages messages) {

    public record Style(Shade color, Icon icon, @Between int price, @About("Only players with this permission can buy it.") Optional<String> permission) { }
    public record Messages(Template saved, Template full) { }

    /** What the file has until the owner changes it. */
    public static Settings usual() {
        var styles = new LinkedHashMap<String, Style>();                 // keeps the order; Map.of doesn't
        styles.put("Cabin", new Style(Shade.BROWN, Icon.of("oak_door"), 500, Optional.empty()));
        styles.put("Castle", new Style(Shade.SILVER, Icon.of("stone_bricks"), 5_000, Optional.of("homes.vip")));
        return new Settings(3, Duration.ofSeconds(30), styles, new Messages(
            Template.of("Saved <aqua><b>{home}</b></aqua>."),
            Template.of(Job.DANGER, "You already have {most} homes. Delete one first.")));
    }
}
```

```java
var onimaru = Onimaru.start(this);
var config = onimaru.config("config.yml", Settings.usual());
var homes = new Homes(config::get);                                       // a Supplier<Settings>, so tests need no file
onimaru.command(Command.of("homes", "See your homes.").permission("homes.use").opens(menus.main())
    .sub(Config.command("homes.admin", config)));                         // /homes reload, for staff and the console
```

`v.success(settings.get().messages().saved().fill("home", name))`. With more to fill in, one call has them all: `fill("home", name, "price", Details.dollars(500))`. Imports: `onimaru.config.*`, `onimaru.text.*`. Add the permission to `plugin.yml` with `default: op`.

## What goes in

Prices, limits, cooldowns, rewards, items, messages, colors, and switches for parts a server may not want. Leave out what no owner asks for: layouts, button positions, internal names. Fewer settings with good values beat many.

## Types

| Setting | Type | In the file |
|---|---|---|
| Number | `int`, `long`, `double`, with `@Between(least = 1, most = 50)`; plain `@Between` is 0 or more | `price: 500` |
| Switch | `boolean` | `sidebar: true` |
| What players read | `Template` | `saved: "Saved <aqua>{home}</aqua>."` |
| A name, world or permission | `String` | `world: "spawn"` |
| Time | `Duration` | `cooldown: 1d12h` |
| Color of an item or category | `Shade` | `color: aqua` |
| Item | `Icon`. The server checks that it exists. Owners can also write `nexo:ruby` (onimaru:custom-textures); those are checked as soon as Nexo has loaded them. `icon.title()` is "Iron Pickaxe". A head with its own skin is `"head:…"`, with the "Value" from a website with heads | `icon: iron_pickaxe` |
| Items and how many | `@Between(least = 1, most = 64) Map<Icon, Integer>` | `torch: 64` |
| How menus sound | `SoundSet`, used with `config.then(s -> onimaru.sounds(s.sounds()))` | `sounds: soft` |
| Colors of the whole plugin | `Map<Job, Color>`, used with `config.then(s -> onimaru.theme(Theme.standard().with(s.colors())))` | `money: "#5CF07A"` |
| One of a few | an enum | `mode: easy` |
| A few things together | another record | lines under it |
| Things the owner adds, renames or removes | `Map<String, ThatRecord>`. The key is the name | `Cabin:` with lines under it |
| Several of one kind, such as words that aren't allowed | `List<String>`, or a list of any type above | lines starting with `- ` |
| May be left out, such as a permission | `Optional<…>`. Misspelled or empty, it never counts as left out: that kit or style isn't used until it's fixed. The same goes for any unknown line in it | |

- Use names an owner understands: `startMoney` becomes `start-money`. `@About` is one plain sentence with the unit or an example. Don't repeat a range or the list of colors: those are added for you.
- Two settings that must fit together: check them in the constructor of the smallest record that has both, and throw `IllegalArgumentException("low can't be more than high.")`. The owner gets to read that, and a thing in a `Map` or a list is left out. Anywhere else the whole file is refused and the old settings stay, so check only what would really break something.
- Large plugins can have a second file, `onimaru.config("messages.yml", …)`. `Config.command("x.admin", config, messages)` reads both again.
- What the owner deletes: a thing in a `Map` or an `Optional` stays away. Any other setting comes back with the plugin's own value.
- A file that can't be used at all, for example after a missing quote, changes nothing: the last settings that worked stay, also after a restart. Onimaru keeps them in the folder `last-good`. Only when that's gone too does the plugin refuse to start.
- A permission for the whole plugin or a command goes in `plugin.yml` and `.permission(…)`. If the owner must choose it, use a `String` with a value of its own, never an `Optional`: a misspelled line could then leave it open.
- **When the place counts**, such as day 1 to 7 or level 1 to 5, use a record with a field for each (`day1`, `day2`) and not a list: a mistake in a list leaves that one out, and the rest move up.
- **Commands as a reward**, for money, ranks or crate keys from other plugins: a `Map<String, String>` from what the player reads to the command, `5 Levels: xp add {player} 5 levels`. Fill in the name with `replace` and run it with `Bukkit.dispatchCommand(Bukkit.getConsoleSender(), …)`, after saving. Only the owner writes these: never let a player's words into one.
- **Changed one of the plugin's own values?** Servers that already have the file keep the old one. Give the owner the exact lines to edit and the reload command, or they will see no change.
- **After release**, only add settings. A renamed one loses the owner's value. A new part of a record in a `Map` must be an `Optional`, or everything the owner made without it is left out.

To give items from the settings: `var thing = Thing.of(icon, amount);`, then `var why = viewer.whyNot(thing); if (why != null) { c.deny(Text.of(Job.DANGER, why)); return; }`, charge, and `viewer.give(thing)`. `whyNot` tells a full inventory from an item the server doesn't have, `fits` and `exists` answer the same with yes or no, and all but `exists` take several things or a list. This works for `nexo:ruby` too; `Material.matchMaterial` doesn't.

## Text

- `Template.of(words)` is for normal messages, `Template.of(Job.DANGER, words)` for what goes wrong. `{name}` is filled in, and `fill` needs a value for each one.
- Tags: a shade such as `<aqua>`, `<b>`, `<money>`, `<value>`, `<action>`, `<danger>`, `<quiet>`, or `<#FF8800>`. End with `</aqua>`.
- What `fill` puts in is never read as tags, so names typed by players are safe. Never put them into the words of a `Template` yourself.
- `fill("kit", Text.name(name, kit.color()))` keeps its own color. A plain value takes the color around it.

## After a reload

`config.get()` is the newest version, and menus that are open are drawn again.

- **Ask each time.** Hand classes a `Supplier<Settings>`, and never keep `Settings` or parts of it in a field.
- **Buttons and screens hold a name, not a record**: `buy("Castle")` looks the style up when it's drawn and again when it's clicked, so the price is always the one shown now. It may be gone: go back to the main menu.
- Players' data also stores the name.
- Something made from settings, such as a repeating task: `config.then(s -> …)` runs now and after each reload. Undo the old one first.

## Test

```java
Settings settings = Settings.usual();
final Homes homes = new Homes(() -> settings);          // a test can change the field, like a reload

@Test void theUsualSettingsAreRight(@TempDir Path folder) {
    var config = Config.of(folder.resolve("config.yml"), Settings.usual());
    assertEquals(List.of(), config.reload());
    assertEquals(Settings.usual(), config.get());
    for (var style : config.get().styles().values()) assertNotNull(Material.matchMaterial(style.icon().id()));
}
```

`Config.of` in tests has no server, so it accepts any item name. Check **every** `Icon` like that, the ones in a `Map<Icon, Integer>` too.

Read the file it makes as if you own the server and know no Java: `config.text()`. Test a changed price while the buying menu is open, and something that was removed.

Tell the owner where the file is (`plugins/<Name>/config.yml`), what they can change, and the reload command.
