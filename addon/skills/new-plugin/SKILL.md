---
name: new-plugin
description: Use when someone wants a new Minecraft or Paper server plugin made with Onimaru, wants Onimaru added to a plugin they already have, or an Onimaru project won't build (wrong Java version, onimaru classes not found).
---

# Starting an Onimaru plugin

Onimaru is a Java framework for Paper 1.21.11 plugins. It ships inside each plugin, so server owners install one jar.

**REQUIRED for new and existing plugins:** use onimaru:commands for every command, onimaru:menus for every menu, onimaru:player-input when players type something or put items in a menu, onimaru:messages for everything said in chat, titles and action bars, onimaru:screen for the sidebar, boss bars and countdowns, onimaru:animations for everything that moves in the world, onimaru:config for everything the server owner may want to change, onimaru:custom-textures for items from Nexo, ItemsAdder or Oraxen, onimaru:saving for everything that must survive a restart, and onimaru:test-plugin before saying it's done.

## A new plugin

```bash
bash "${CLAUDE_PLUGIN_ROOT}/tools/new-plugin.sh" <folder> <PluginName> <package>
bash "${CLAUDE_PLUGIN_ROOT}/tools/new-plugin.sh" ./CoolKits CoolKits com.example.coolkits
```

The folder must be new or empty. The script prints the exact build command, with a Java 21 it found. Add `--offline` if there's no internet. Run that command before changing anything, so later failures are yours. The plugin lands in `build/libs/`.

| File | What it's for |
|---|---|
| `<PluginName>.java` | Starts Onimaru and registers commands |
| `Menus.java` | Every menu. Holds no server code, so tests can open it |
| `MenusTest.java` | Clicks through the menus and takes pictures |
| `plugin.yml` | Permissions; the command is registered in code. Everyone has the example permission: use `default: op` for staff commands |

Replace the "Say Hello" example with the real plugin. In a plugin without menus, delete `Menus.java` and turn `MenusTest.java` into the test of its commands and messages: its `studio` lines stay the same. Prices, cooldowns, messages and other values an owner may want to change go in the config from the start. Put the rules that use them in plain classes with no Bukkit in them, so they can be tested without a server.

## A plugin that already exists

1. If the project isn't in git, copy it to a folder next to it first and tell the owner where. Then build it unchanged, so you know it worked before you started.
2. `bash "${CLAUDE_PLUGIN_ROOT}/tools/new-plugin.sh" --libs <plugin folder>`. It also prints the build command.
3. Merge `${CLAUDE_PLUGIN_ROOT}/template/build.gradle.kts` into its build. Take all of `plugins`, `repositories`, `dependencies`, the Java 21 line and `tasks`, and keep what the project already had, its `group` and `version` included. Leave out `processResources` if its `plugin.yml` already works. `PACKAGE` in the relocate line is the plugin's own package.
4. Set `api-version: "1.21.11"` in `plugin.yml`, and tell the owner the plugin now needs Paper 1.21.11.
5. Call `Onimaru.start(this)` once in `onEnable` and keep the result.
6. Move over the menus you were asked to. For each, delete the old inventory code and its click listener. Commands, permissions and saved data stay as they are.

Projects on Maven or Paper older than 1.21.11 aren't supported yet: say so and stop.

## What Onimaru covers today

| Need | Use |
|---|---|
| Commands, menus, sounds, chat, titles, action bars, announcements, the sidebar, boss bars, countdowns | Onimaru |
| Name tags, signs, text in the world | Paper's own, with words from `onimaru.component(Text)` so colors match |
| Typing in a box, putting items in a menu | Onimaru (onimaru:player-input) |
| Settings, prices, colors and texts in a file | Onimaru (onimaru:config) |
| Saving players' data, money | A small class of the plugin's own, and Vault (onimaru:saving) |
| Nexo, ItemsAdder, Oraxen items | Onimaru (onimaru:custom-textures) |

Keep listeners (`BlockBreakEvent`, `PlayerQuitEvent`) to a few lines that call a class of yours with ids and `Viewer`s, so tests can play the whole game without a server.

Tell the owner in one line about every value you made up, such as prices or cooldowns.
