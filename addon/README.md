# Onimaru for Claude Code

Makes Claude good at Minecraft plugins. It uses the Onimaru framework for commands, menus and messages, draws them the way the game does, looks at the pictures and fixes what's off, then clicks through the plugin like a player would.

Eleven skills load by themselves when they fit:

- **new-plugin** starts a plugin, or adds Onimaru to one you have
- **commands** adds commands with suggestions and clear errors
- **menus** makes and improves menus
- **player-input** lets players type in a box or put their own items in a menu
- **screen** makes the sidebar, boss bars and countdowns
- **messages** covers chat, chat buttons, titles, action bars and announcements
- **animations** makes things move in the world, looks at every step from three sides and fixes what's off
- **custom-textures** uses items from Nexo, ItemsAdder and Oraxen as icons, and draws them
- **config** keeps prices, texts and colors in a file the server owner can change
- **saving** remembers cooldowns, claims and purchases after a restart, so nobody pays twice or gets nothing
- **test-plugin** tests the plugin and gets it on a real server

The agent **animation-reviewer** looks at a finished animation without knowing how it was made.

You need Java 21, and Minecraft 1.21.11 opened once in the launcher so menus can be drawn. Pictures of animations also need Edge or Chrome. Plugins run on Paper 1.21.11.

To try it from this folder: `claude --plugin-dir <this folder>`

Free, under the MIT license. You may sell the plugins you make with it; the license text is already inside their jars.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. Onimaru contains none of Minecraft's files: it draws with the game already on your computer.
