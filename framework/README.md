# Onimaru framework

- `core`: commands, menus, item slots, text boxes, messages, titles, action bars, the sidebar, boss bars, settings files, colors and sounds as plain data, plus the style checks
- `render`: draws a menu as a picture, using the Minecraft files already on this computer and the resource packs of Nexo, ItemsAdder and Oraxen, and has the test tools
- `paper`: opens menus on a Paper server, with items from Nexo, ItemsAdder and Oraxen when they are there
- `demo`: a small shop made with both

After a change, run `gradle publishAllPublicationsToAddonRepository` so the Claude add-on in `../addon` gets it.

Needs Java 21. `gradle test` runs every check and puts the pictures in `demo/build/pictures`. The first time a picture has a head with its own skin, that skin is downloaded from Minecraft's skin server and kept in `build/skins`; the tests here use painted ones instead.

`start-server.cmd` starts a Paper test server in `demo/run` that only this computer can join. Try `/shop` (Sell Items next to Close takes your own items, and Type an Amount in a buy menu opens a text box, and Player Heads has heads with their own skins), `/sell`, `/heads`, `/kits`, `/sounds`, `/messages`, `/buy`, `/coins`, `/remind` and `/screen`. `/kits reload` reads `demo/run/plugins/Kits/config.yml` again. With Nexo, ItemsAdder or Oraxen in `demo/run/plugins`, `/items` and Custom Items in `/shop` show their items.
