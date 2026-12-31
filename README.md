<p align="center"><img src="logo.svg" alt="Onimaru" width="420"></p>

**Claude makes great Minecraft plugins.** Onimaru is a free add-on for Claude Code with its own Java framework for Paper 1.21.11. Claude builds menus, commands, messages, titles, sidebars, boss bars, settings files and animations with it, draws them the way the game does, looks at the pictures and fixes what's off. Then a pretend player clicks through every menu before you do.

## Install

```
claude plugin marketplace add crownalonedev/onimaru
claude plugin install onimaru@onimaru
```

Then open an empty folder in Claude Code and ask for what you want: *"Make me a daily rewards plugin."*

You need:

- [Claude Code](https://claude.com/claude-code)
- Java 21
- Minecraft 1.21.11, opened once in the launcher, so menus can be drawn. Nothing of the game is included here
- Edge or Chrome, only for pictures of animations

## What's in here

| Folder | What it is |
|---|---|
| `addon` | The Claude Code add-on, with the finished framework inside |
| `framework` | The source of the framework, its tests and a demo shop |
| `examples/Kits` | A small plugin made with it: kits with prices and cooldowns |

This is version 0.1, so things may still change. It works on Paper 1.21.11 only. Icons from Nexo were tried on a real server; ItemsAdder and Oraxen were only tested against stand-ins, so please say so if something is off.

## Contact

Onimaru is made by [crownalonedev](https://github.com/crownalonedev). For questions, problems or anything else, [open an issue](https://github.com/crownalonedev/onimaru/issues). There is no email address yet.

## License

MIT. Use it for anything, also for plugins you sell. The animation viewer contains [three.js](https://threejs.org), also MIT.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. Onimaru is independent, and isn't connected to Anthropic, Nexo, ItemsAdder or Oraxen.
