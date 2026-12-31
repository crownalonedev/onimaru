---
name: messages
description: Use when an Onimaru plugin says something to players outside a menu, such as chat messages, clickable accept/deny buttons, links, titles, action bars, broadcasts or announcements, or when message colors, prefixes or wording need work.
---

# Onimaru messages

Say what a word is for, and Onimaru picks the color. After each change, **look at the picture** of the screen.

## Example

```java
private final Receiver everyone;        // onimaru.everyone(), handed in by the plugin

void ask(Viewer from, Viewer to) {
    to.ask(Text.name(from.name(), Shade.AQUA).plus(Job.LABEL, " wants to duel you.  ")
        .plus(Text.button("Accept", Job.CONFIRM, "to accept", v -> accept(from, v)))
        .plus(Job.LABEL, "  ")
        .plus(Text.button("Deny", Job.DANGER, "to say no", v -> deny(from, v))));
    from.success(Text.of(Job.LABEL, "You asked ").plus(Text.name(to.name(), Shade.AQUA)).plus(Job.LABEL, " for a duel."));
}

void won(Viewer winner, Viewer loser) {
    winner.title(Title.of("You Won", Shade.GREEN).under("against " + loser.name()).stay(Duration.ofSeconds(4)).sound(Cue.WIN));
    everyone.tell(Text.name(winner.name(), Shade.AQUA).plus(Job.LABEL, " won a duel against ").plus(Text.name(loser.name(), Shade.AQUA)).plus(Job.LABEL, "."));
}
```

## Which one

| The player | Use |
|---|---|
| Did something and it worked | `success(text)`: chat and a happy sound |
| Did something and it couldn't be done | `deny(text)`: chat and a low sound |
| Should know, and may want to read it again | `tell(text)`: chat |
| Must decide | `ask(text)` with `Text.button`s: chat and a sound, so it isn't missed |
| Asked for a list, such as a top ten | `tell(heading, lines)` |
| Is waiting for something with an end, or fighting something with health | a boss bar or `countdown` (onimaru:screen) |
| Needs it for a few seconds: combat, a pickup | `actionBar(line, Duration.ofSeconds(5))` |
| Has a big moment, a few times an hour at most: a win, a new level, a round starting | `title(Title.of("Level Up", Shade.GREEN).under("You reached level 5").sound(Cue.WIN))`. It stays 2.5 seconds unless you set `.stay(…)` |
| Is one of everyone, and all of them should stop and read: an event, a giveaway, a restart | `announce(Announcement.of("Double Coins", Shade.ORANGE).line("…").buttons(…))`: a block with its own sound |

News that happens often, like a won duel, is a plain `everyone.tell`. Use one of these for one event, never the same words in two places. If the news is about a death, clear the game's own death message, or players read it twice.

## Who gets it

`onimaru.viewer(player)` is one player, `onimaru.everyone()` is whoever is online at that moment, `onimaru.all(players)` is a team. All are a `Receiver`. In a menu click it's `c.viewer()`, `c.success` and `c.deny`. Classes take a `Receiver` or `Viewer`, not a Bukkit `Player`, so tests can hand them a `PretendPlayer`, or `PretendPlayer.all(steve, alex)` for a team and `PretendPlayer.everyone(steve, alex)` for everyone. A `Viewer` has `id()` and `name()`. Keep the `id()` for later, not the `Viewer`: it stops working when the player rejoins.

## Words

| Want | Write |
|---|---|
| Normal words, a value, an amount of money | `Text.of(Job.LABEL, …)`, `Job.VALUE`, `Job.MONEY`, joined with `.plus` |
| A player or an item | `Text.name(name, shade)`, the shade it has in menus |
| What went wrong | the whole sentence in `Job.DANGER` |
| A button | `Text.button("Accept", Job.CONFIRM, "to accept", v -> …)`: works once for each player, for five minutes. After that a click does nothing |
| A website | `Text.link("our rules", "https://…")` |
| Copy, or fill in the chat box | `.copies("play.example.com")`, `.suggests("/msg Steve ")` |
| More when pointing at it | `.hover(line, line)` |
| The plugin's name in front of chat | once, at the start: `Onimaru.start(this).tag("Duels", Shade.RED)`. Never in the text itself |

- **Full, short sentences** with a period, that fit one line: about 50 letters including the tag. The longest player name is 16 letters, so take a picture with one; wrapping is fine only then. No capitals for shouting, no symbols, one "!" at most in a win.
- **Errors say what to do next**: "You need $300 more to buy that.", not "Insufficient funds".
- **Titles are one to three words** without a period; the rest goes in `under`. In titles and action bars use `Job.VALUE` instead of `Job.LABEL`: they have no dark box behind them.
- **Announcements** have a heading and one to three short lines, about 50 letters each. Put a long item name on a line of its own. `line` and `under` also take a `Text`, for names in color.
- **A button opens a menu** with `v -> v.open(menus.main())`. In a message from the settings, the owner writes `{button}` where it goes: `fill("button", Text.button("Open", Job.CONFIRM, "to open", v -> v.open(menus.main())))`.
- **Greeting a player who joins:** in `PlayerJoinEvent`, wait two seconds with `runTaskLater(plugin, …, 40)` and check `player.isOnline()`, or the line is lost between the others. One line, with `tell`: `ask` is for what can't wait. Say it only when there is something to do.
- **Check again inside a chat button.** It can be pressed minutes later: the other player may have left, or the money may be gone. Then `deny` and say so. Buttons aren't taken away from chat, so also handle Accept after Deny. For a shorter limit than five minutes, keep the end time yourself and tell both players when it runs out.
- **Sounds come from cues**: `ask`, `success`, `deny` and `announce` play theirs, and a title takes `.sound(Cue)`. `play(Cue.WIN)` works alone too. The others are SUCCESS, DENY, ASK, ANNOUNCE and TICK, and those of menus. Never send one event two sounds.
- **Keep timers out of the rules**: a class with `tick()` called once a second by the plugin can be tested by calling `tick()` in a loop.

## Look at it

```java
var steve = new PretendPlayer("Steve").tag("Duels", Shade.RED);
duels.ask(alex, steve);
assertEquals("Alex wants to duel you.  [Accept]  [Deny]", steve.messages().getLast());
studio.shootScreen("request", steve, "Accept");     // chat open, mouse on Accept
steve.clickChat("Accept");
steve.pass(Duration.ofSeconds(3));                  // titles, action bars and old chat go away, countdowns go on; your own timers don't
studio.shootScreen("after", steve);                 // what is on the screen now
```

`titles()`, `actionBars()` and `sounds()` list the rest. `messages()` leaves out the tag. `shootScreen` checks the style of everything that player was told so far, so shoot each player at least once. Open the PNGs in `build/menus` with Read and check that each message fits one line, names stand out, and nothing says the same thing twice. A failed style check names the words; fix the message, never the check.

Anything else: unzip the `-sources.jar` files under `libs/onimaru` into `build/`.
