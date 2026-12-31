---
name: screen
description: Use when an Onimaru plugin shows something on the screen for longer than a message, such as a scoreboard, sidebar, boss bar, health bar, progress bar, event timer or countdown, or when a scoreboard flickers, shows red numbers or doesn't update.
---

# Onimaru sidebar, boss bars and countdowns

You write what it says **now**, as a function of the player. Onimaru calls it every second, sends only what changed, shows it to players who join, and cleans up when they leave. So keep no timers, scoreboards, teams or `BossBar`s of your own.

## Example

```java
/** What players see around the edge of their screen. No server code, so tests can read it. */
public final class Screens {
    private final Game game;
    public Screens(Game game) { this.game = game; }

    public Sidebar lobby(Viewer v) {
        var stats = game.stats(v.id());
        return Sidebar.of("Duels", Shade.RED)
            .heading("You", Shade.AQUA).value("Rank", Text.name(stats.rank(), Shade.PURPLE)).money("Money", stats.money())
            .heading("Server", Shade.ORANGE).value("Playing", game.playing())
            .foot("play.example.com");
    }

    /** Both fighters see the same numbers, and the fight starts when the bar is empty. */
    public Countdown start(Receiver both, Runnable fight) {
        return both.countdown("duel", Duration.ofSeconds(10),
            left -> Bar.of(Tint.YELLOW, Text.of(Job.VALUE, "The duel starts in ").plus(Text.name(Details.time(left), Shade.ORANGE))), fight);
    }
}
```

In `onEnable`: `onimaru.everyone().sidebar(screens::lobby);`. Imports: `onimaru.hud.*`, `onimaru.hud.Bar.Tint`, `onimaru.menu.*` (Viewer, Details), `onimaru.message.Receiver`, `onimaru.text.*`.

## Which one

| Players should | Use |
|---|---|
| Always see a few facts about themselves and the server | the sidebar |
| Follow one thing until it ends: a boss, an event, a goal | a boss bar |
| Wait for something | `countdown` |
| Know something for a few seconds | an action bar (onimaru:messages) |

Say a thing in one place. A countdown needs no chat message for every number, only a title or `announce` for the big moment at the end.

## Sidebar

| Want | Write |
|---|---|
| Everyone, also players who join later | `onimaru.everyone().sidebar(screens::lobby)`, once |
| Another one during a game | the same function decides: `game.has(v.id()) ? race(v) : lobby(v)`. Nothing to take back afterwards |
| Another one for a short moment | `onimaru.all(players).sidebar(…)`, until `clearSidebar()` on them or until they leave the server |
| A number that just changed, like a broken block | `v.redraw()`. Otherwise it follows within a second |
| Hide it for someone | the function returns `null`, for example when they turned it off |
| A line with a value | `.value("Kills", 3)`, `.money("Money", 12450)`, `.good("Shield", "On")`, `.bad("Lives", 1)` |
| A value in its own color | `.value("Rank", Text.name("Samurai", Shade.RED))` |
| Parts with bullets | `.heading("You")`, or `.heading("You", Shade.AQUA)` with its own color. The lines after it belong to it |
| No parts, for three or four lines | `.gap().value(…).value(…)` right after `Sidebar.of` |
| Anything else | `.line(text)`, `.gap()`, `.foot("play.example.com")` |

- **Three to eight values.** Leave out what players can't use right now. The game shows 15 lines at most, headings and gaps included.
- **Short lines**: about 25 letters, a bit fewer when bold. Shorten long names yourself, and try the longest value it can have.
- Give each heading its own shade. Words are `Job.VALUE`, never `Job.LABEL`: gray gets lost in the world behind it.
- **It runs every second for every player.** Read values from memory, never a file or a database.
- One plugin per server should own the sidebar. Give it a `boolean sidebar` in the settings (onimaru:config), for servers that already have one.
- Players with a sidebar have their own Bukkit scoreboard. Teams for name tags or collision made on the main scoreboard don't show for them, so add those to `player.getScoreboard()`.

## Boss bars

`receiver.bar("boss", Bar.of(Tint.RED, words).fill(health, maxHealth).parts(10))`

- `onimaru.everyone().bar(…)` and its countdowns also reach players who join later.
- **A bar for one player or a team is gone when they leave the server.** If the thing goes on without them, such as a quest or a boss they can come back to, show it once for everyone and let the function decide: `onimaru.everyone().bar("boss", v -> game.boss(v.id()))`, with `null` for players who have none, and `v.redraw()` after a hit. Countdowns come back by themselves.
- **The id names the thing**: the same id changes the bar that's there, another id adds one below it. `hideBar("boss")` takes it away. Always hide it when the thing ends, also when it ends early.
- Changes only when something happens, like a hit: call `bar(id, bar)` again then. Changes by itself, or differs for each player: `bar(id, v -> …)`, and return `null` to hide it for some.
- Tints are PINK, BLUE, RED, GREEN, YELLOW, PURPLE and WHITE; the game has no others. RED for enemies and danger, GREEN for goals, YELLOW for waiting.
- Words are one short line without a period, in `Job.VALUE`, with the name or number that matters in color. Two bars at once at most.

## Countdowns

`Countdown timer = receiver.countdown(id, time, left -> bar, done)` empties the bar, ticks for the last three seconds, takes the bar away and runs `done` once. The fill is done for you.

- `timer.stop()` cancels it: use it when a player leaves or the event is called off. Then `done` doesn't run. Hiding the bar doesn't stop the time.
- The same id for the same players replaces the one before it, so a command used twice doesn't count twice.
- Different for each player: `(v, left) -> bar`, such as "You're in" for some, or `null` for no bar.
- `done` runs even if everyone left. Check again there who is still online.
- When someone quits, take them out of the game in `PlayerQuitEvent`, and stop the countdown if too few are left.
- Write the time with `Details.time(left)`: "2m 30s".

## Test and look

```java
var steve = new PretendPlayer("Maximilian_12345").tag("Duels", Shade.RED);
PretendPlayer.everyone(steve).sidebar(screens::lobby);
assertEquals("• Money: $12,450", steve.sidebar().get(4));        // the title is line 0, and gaps count
screens.start(PretendPlayer.all(steve, alex), () -> fought.add("yes"));
assertEquals(List.of("The duel starts in 10s"), steve.bars());
studio.shootScreen("start", steve);
steve.pass(Duration.ofSeconds(10));                              // countdowns go on for everyone in them, and finish
assertEquals(List.of("yes"), fought);
```

`shootScreen` draws everything together: sidebar, bars, chat, title and action bar. `hud(false).bars()` has the fill of each bar. Take the picture of what happens at the end right after the `pass` that ends the countdown. Shoot the sidebar with the longest values, and once with a boss bar. Open the PNGs in `build/menus` with Read: the sidebar should be narrow, and the important number easy to find.

Anything else: unzip the `-sources.jar` files under `libs/onimaru` into `build/`.
