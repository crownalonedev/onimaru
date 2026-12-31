---
name: test-plugin
description: Use when testing an Onimaru plugin, before calling one finished, when a button does nothing or the wrong thing, when players lose money or items or have the wrong cooldown, or when someone wants to try the plugin on a real Minecraft server.
---

# Testing an Onimaru plugin

Three steps, from quick to real. Report which ones you ran. `bash "${CLAUDE_PLUGIN_ROOT}/tools/new-plugin.sh" --build-command` prints the command that builds the plugin and runs its tests, with a Java 21 it found.

**Something is broken?** If the project isn't in git, copy it to a folder next to it first and tell the owner where. Build it unchanged. Then, for each complaint: a test that does what the player did and fails, the fix, the test again. Look for the same mistake in the other buttons. The tests that were there passed with the bug in place, so go through the whole list below too.

## 1. Click through it

`PretendPlayer` opens menus and clicks buttons by name, with no server.

```java
var player = new PretendPlayer("Steve");
player.open(menus.main());                    // open can't be chained, click can
player.click("Miner").click("Buy Kit");
assertEquals(1_500, bank.balance(player.id()));
assertEquals("You bought the Miner kit.", player.messages().getLast());
assertTrue(player.details("Miner").toString().contains("Ready in"));
```

For a full inventory or an item the server doesn't have: `player.room(false)`, `player.missing("nexo:ruby")`. `player.given()` lists the items they got. `player.icon("Miner").glint()` tells whether a button shines. `player.sounds()` lists what was heard, such as `[CLICK, SUCCESS]`. `player.clickChat("Accept")` clicks a button in chat; `titles()`, `actionBars()`, `sidebar()` and `bars()` list what is on the screen. `player.read()` gives the whole page as words. `click(name, Click.Kind.RIGHT)` for other clicks. Page buttons are "Next page" and "Previous page". Clicking a blocked button throws `AssertionError`, so test those with `assertThrows`. Menus that call `as(Player.class)` need `.with(Player.class, …)`; better, keep server code behind a small interface of yours and give tests a simple version.

For cooldowns and streaks, give your class an `InstantSource`: `InstantSource.system()` in the plugin, `() -> now` in tests, with a field you move forward. Then `player.refresh()`.

Cover each of these that the plugin has: **two players**, where one buys and the other's cooldown, balance and stock stay as they were; not enough money, cooldown running, no permission, a full inventory with the balance the same afterwards, a restart in between (onimaru:saving), the last item sold, an empty list, more than 28 things (two pages), the confirm screen left open until the price or balance changed.

## 2. Look at the pictures

`Studio` needs that Minecraft version run once in the launcher on this computer. **REQUIRED:** follow "Look at it" in onimaru:menus and onimaru:messages, and in onimaru:animations, and "Test and look" in onimaru:commands, onimaru:screen and onimaru:player-input. Menus on 1.21.11 were compared with the real game. The note "not verified against the real game yet" on messages, other versions and worn items is about Onimaru, not the plugin: ignore it. If the game isn't installed, `Studio.jar(path, version)` takes another copy; if there is none, tell the owner the look wasn't checked.

## 3. Try it on a real server

`./gradlew runServer` starts Paper with the plugin inside.

- The first run downloads Paper. Ask before you start it, unless the owner already asked for a running server. "Unknown Paper Version" means the download failed: give the owner the command to run later.
- It then stops until `run/eula.txt` says `eula=true`. That is agreeing to Minecraft's EULA (https://aka.ms/MinecraftEULA), so **the owner makes that change, not you**, even when they're in a hurry.
- It keeps running until stopped, so start it in the background. The owner joins `localhost`. Read the output for `WARN` and `ERROR` lines with the plugin's name.

When something depends on days, the owner can't wait a week to see it: offer a staff command that moves one player on, such as `/daily test <player> <day>`.

Giving items, permissions, sounds and other plugins can only be checked here. If you skipped this step, list those as not tested.
