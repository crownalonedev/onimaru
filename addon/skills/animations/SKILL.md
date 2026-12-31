---
name: animations
description: Use when something in the world of an Onimaru plugin moves, such as crate openings, floating items or text, level-up effects, spinning prizes, block or item displays, display entities, cutscenes, or particles and sounds that belong together, and when such an animation looks wrong, jumps, clips, is too late or stays behind.
---

# Animations

An animation is a data file. Onimaru plays it with display entities that the player's game moves by itself, shows it only to who should see it, and takes everything away again however it ends. So never spawn a display, start a timer that moves things, or write cleanup for one yourself.

## The file

`src/main/resources/animations/reveal.json`. Small letters, digits, `_` and `-` in the name.

```json
{
  "format": 1,
  "length": 60,
  "moments": { "land": 12, "name": 20, "leave": 50 },
  "preview": { "prize": "diamond", "name": "Diamond" },
  "tracks": {
    "prize": {
      "item": "{prize}",
      "position": [
        { "at": 0, "to": [0, 2.5, 0] },
        { "at": "land", "to": [0, 0.5, 0], "ease": "quad-in" },
        { "at": 17, "to": [0, 0.8, 0], "ease": "quad-out" },
        { "at": 22, "to": [0, 0.5, 0], "ease": "quad-in" }
      ],
      "rotation": [{ "at": 0, "to": [0, 0, 0] }, { "at": 60, "to": [0, 720, 0] }],
      "scale": [{ "at": 0, "to": 0 }, { "at": 6, "to": 1, "ease": "back-out" }, { "at": "leave", "to": 1 }, { "at": 60, "to": 0, "ease": "back-in" }]
    },
    "label": {
      "text": [{ "at": "name", "to": "<orange><b>{name}</b></orange>\n<gray>Click to take it</gray>" }],
      "position": [{ "at": "name", "to": [0, 1.4, 0] }],
      "scale": [{ "at": "name", "to": 0 }, { "at": "name+6", "to": 1, "ease": "back-out" }, { "at": "leave", "to": 1 }, { "at": 58, "to": 0, "ease": "quad-in" }]
    }
  },
  "particles": [{ "at": "land", "type": "crit", "position": [0, 0.1, 0], "count": 12, "spread": [0.3, 0.05, 0.3], "speed": 0.2 }],
  "sounds": [{ "at": "land", "type": "block.anvil.land", "volume": 0.4, "pitch": 1.5 }]
}
```

- **Time** is in ticks, 20 a second. `at` is a tick, a moment, or `"land+5"`. Use moments for everything that belongs together, so it stays together when you change it. Particles and sounds also take a list: `"at": [0, 3, 6]`.
- **Places** are in blocks from the middle of the floor: x to the right as the viewer sees it, y up, z toward the viewer. `position` is the middle of an item or block and the bottom of a text. A block of size 1 on the floor is at y 0.5.
- **Rotation** is in degrees and really turns that far: 0 to 720 is two turns. y spins it, x tips it toward the viewer, and a positive z rolls it counterclockwise as the viewer sees it. More than 60 degrees in one tick looks like flickering.
- **Scale** is one number, or `[x, y, z]` to stretch it. An item, a block and a line of text that says 1 are 1, 1 and a quarter of a block high.
- **A track** has one of `item`, `block` (`"oak_log[axis=x]"`) or `text`, as one value or as keys that swap it: `[{ "at": 0, "to": "stone" }, { "at": 9, "to": "" }]`. Items are written as in menus, also `nexo:ruby`. `"facing"` is `fixed` (usual for items and blocks), `player` (usual for text, always toward each viewer) or `upright`. All three work for each kind. `"bright": true` ignores the darkness around it.
- **`ease`** is on the key it arrives at: `linear`, `hold` (jumps there), or `sine`, `quad`, `cubic`, `quart`, `expo`, `circ`, `back`, `elastic`, `bounce` with `-in`, `-out` or `-in-out`.
- **`{names}`** are filled in by the plugin. Each needs an example in `preview`, for pictures and the debug command. Every line of a text closes its own colors: `<red>`, `<orange>`, `<brown>`, `<green>`, `<cyan>`, `<aqua>`, `<blue>`, `<purple>`, `<magenta>`, `<pink>`, `<white>`, `<silver>`, `<gray>`, or `<#FFC83D>`.
- Particles have `type`, `position`, `count`, `spread`, `speed`, and dust has `color` and `size`. Block and item particles don't work in files.

Put files together in another file. Same-named tracks that follow each other stay one thing, so they can flow into each other.

```json
{ "format": 1, "sequence": [
  { "play": "spin", "loop": 3 },
  { "delay": 5 },
  { "parallel": [{ "play": "reveal" }, { "play": "sparks" }] }
] }
```

## In the plugin

```java
var show = onimaru.animation("reveal").fill("prize", itemStack).fill("name", prize.name())
    .whenOver(ending -> opening.remove(id))
    .playInFrontOf(player);                                 // or .play(location, player), or .playNearby(location, 24)
```

- `playInFrontOf(player)` is only for them, far enough away to see all of it. For others too: `show.playNearby(Performance.inFrontOf(player, show.distance()), 32)`, with everything filled in first.
- `play(where, players…)` is only for them; `playNearby(where, blocks)` for everyone close, also who comes later. The front faces the way the `Location` looks. For a crate, use the middle of the block above it and the crate's direction.
- **Give the reward before it plays.** A player can leave halfway. `whenOver` runs once, however it ends (`FINISHED`, `CANCELED`, `LEFT`, `UNLOADED`, `DISABLED`, `FAILED`), so it's for freeing the crate, not for prizes.
- `.loop()` before `play` repeats until `show.cancel()`. `show.playing()` says whether it still goes.
- `fill` takes a real `ItemStack` for an item. The same `ItemStack` in a text gives its name.
- `show` can also `pause()`, `resume()`, `speed(0.25)` and `jump(30)`, and tells its `tick()`, `length()` and `paused()`.
- The server owner can put a changed copy in `plugins/<Plugin>/animations/`. It's read again when it changes.
- `onimaru.command(onimaru.animationTool("myplugin.animations"))` adds `/animation play`, `pause`, `slow`, `jump` and `stop` for whoever has that permission. They work on whatever that player saw start last, also when your plugin played it, so staff need nothing more. `slow` also counts for what plays only for them later, until they set it to 1. Add the permission to `plugin.yml` with `default: op`.

## Big scenes

When many parts move as one, such as a gate that is cut in two, work their places out in a small Python script that writes the JSON, and keep the script in the project. Give parts keys with `""` for when they aren't there yet or anymore, so nobody's game draws them. About 60 parts at once is fine for one player; for scenes that many see, stay below 20.

## Make it feel good

- Things that fall use `quad-in`, and bounce with keys as above. `bounce-out` hits the floor for the first time at 36% of its way, so a sound at its key is late.
- Grow in over 4 to 8 ticks with `back-out` and shrink away with `back-in`. Nothing should pop in or out at full size. To shrink a block onto the floor, move its middle down to y 0 with the same ease.
- One thing at a time gets attention: first the hit, then the name. A crate takes 3 to 6 seconds, a small effect 1 to 2.
- Something that glows needs light around it, not only `"bright": true`: thin rays made of the text `|` in a light color with `"facing": "fixed"`, turned around z and growing with `back-out`, a little behind the thing.
- Every hit has a sound and a few particles in the same tick.

## Look at it

`./gradlew animations --args="shoot reveal"` saves `build/animations/reveal.png`, with up to 8 ticks from the front, the side and the top, and `reveal.txt` with what a picture can't show: jumps, things inside each other or the floor, late sounds and leftovers. Pick up to 16 ticks with `"shoot reveal 10,11,12,13"`, and do that for anything longer than three seconds, or you miss half of it. Each picture replaces the last one. Try something else than the preview with `"shoot reveal prize=anvil"`, take every animation with `"shoot all"`, and read only the numbers with `"check reveal"`. It needs Minecraft 1.21.11 opened once in the launcher, and Edge or Chrome.

If Gradle says there's no task `animations`, add this inside `tasks { }` in `build.gradle.kts`:

```kotlin
register<JavaExec>("animations") { classpath = configurations.testRuntimeClasspath.get(); mainClass = "onimaru.film.Film"; workingDir = projectDir }
```

Repeat until there's nothing left to fix:

1. Shoot it. Read the picture and the numbers yourself, and write down what's wrong, with the tick.
2. Give the **onimaru:animation-reviewer** agent the full paths of the picture and the text file, and one sentence about what it should look like. Don't tell it what you changed or what you think of it.
3. Fix everything under "To fix" and what the reviewer calls wrong. Decide on each "To look at": a sword inside the block it cuts is meant to be there. Then shoot again, with ticks around what you changed.

In a test: `try (var film = Film.of(Path.of("src/main/resources/animations"))) { assertEquals(List.of(), film.review("reveal").fix()); }`

The owner can watch it with `./gradlew animations`, which opens a viewer in the browser with a time bar, slow motion, sound and a camera to drag. It keeps running until it's stopped.

Pictures say "not verified against the real game yet", because particles move only roughly like in the game, and blocks around it aren't there. Say that in your report, and have the owner compare: `/animation jump 24` in the game holds the same tick as `shoot reveal 24`.
