---
name: custom-textures
description: Use when an Onimaru plugin should show or give items with their own textures from Nexo, ItemsAdder or Oraxen, when a custom icon shows as paper on the server or as a pink and black square in a picture, or when players put custom items in a menu.
---

# Items with their own textures

An item from Nexo, ItemsAdder or Oraxen is an `Icon` like any other. Write its plugin in front of its name:

| Plugin | Name |
|---|---|
| Nexo | `nexo:ruby` |
| Oraxen | `oraxen:ruby` |
| ItemsAdder | `itemsadder:gems:ruby`, with the namespace in the middle |

```java
Button.of("nexo:ruby").name("Ruby", Shade.RED).onClick("to buy", c -> …)      // also .count(16) and .shiny()
var rubies = Thing.of("nexo:ruby", 3);
var why = viewer.whyNot(rubies);                                              // no room, or the server doesn't have it
if (why != null) { c.deny(Text.of(Job.DANGER, why)); return; }
bank.pay(…);
viewer.give(rubies);                                                          // the real item
```

- Never call those plugins yourself or add them to the build. The plugin also has to run without them.
- `give` throws when the item is missing or hasn't loaded yet, so always ask `whyNot` before the player pays. Test it with `player.missing("nexo:ruby")` and `player.room(false)`.
- A button only looks like the item. It never counts as the real one.
- Items players put in a menu come with the same names: `thing.icon().id()` is `nexo:ruby`, and `thing.plain()` is true for one that wasn't changed. A ruby made of an emerald is never `minecraft:emerald`, so shops don't mix them up.
- `onimaru.customItems()` lists every one on the server. It's empty until a moment after the server started, so call it inside a screen, never in `onEnable`. Give menus a `Supplier<List<Icon>>`, so tests can use their own list.
- Add `softdepend: [Nexo, ItemsAdder, Oraxen]` to `plugin.yml`.

## Which names to use

Only names the owner gave you or that you found: `run/textures/<plugin>.json` has all of them after the test server ran once. Never guess one. If the plugin is for other people's servers, put every custom icon in the config (onimaru:config, type `Icon`) with a Minecraft item as its usual value, because their items have other names. An owner who also wants their own items gets them in `run/plugins/<PluginName>/config.yml`; tell them to copy that file to their server.

## See them in pictures

The test server saves how the items look, and `Studio` reads that by itself.

1. The owner puts the jar of Nexo, ItemsAdder or Oraxen in `run/plugins/`. These are paid plugins, so never download them. Their own item files go in that plugin's folder in `run/plugins/`.
2. Tell the owner before the first start: these plugins may upload the resource pack to a website so players can download it. Their settings can turn that off.
3. Run `./gradlew runServer` (onimaru:test-plugin) until its log says the pack is ready, then stop it. Run it again after items changed.
4. Take pictures as always. Another project's server: `Studio.minecraft("1.21.11").textures(Path.of("…/run/textures"))`.

| The picture says | Do this |
|---|---|
| "can't be drawn until the test server has run once" | The steps above. If the owner doesn't have the plugin here, say which icons weren't checked |
| "There was no nexo:rubi … Did you mean nexo:ruby?" | Fix the name |
| "its resource pack isn't at …" | The pack wasn't finished yet, or another location is set in that plugin |
| "can't be read. Turn off its protection …" | On the test server only. ItemsAdder: `/iazip --uncompressed --apply-to none` also writes a pack that can be read. Oraxen: set `unprotected-location` |
| "has a special shape that can't be drawn yet" | A limit of the pictures for a few rare shapes, such as a copper golem statue that sits. Fine in the game |
| "The skin … couldn't be downloaded" | A head with its own skin needs internet the first time. It's kept in `build/skins` |
| "There is no skin … on Minecraft's skin server" | The skin is wrong. Ask the owner for the "Value" again |
| "A player's own skin only shows in the game" | Fine. The picture shows one of the usual skins |
| "is invisible on purpose" | Fine. Such items are for menus with a painted background |

## On the server

The console says when a name is wrong or its plugin is missing, and the button shows paper. Until the items have loaded it shows paper without a warning, and changes by itself. After a reload of those plugins, open menus change too.

Players only see the textures after they accept the resource pack, so join once and look. If the server has none of the three plugins, use heads with their own skins (`Icon.head`, in onimaru:menus) and normal Minecraft items instead.

Not in Onimaru: painted menu backgrounds, custom blocks and furniture in the world, making textures.
