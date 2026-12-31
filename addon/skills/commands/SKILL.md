---
name: commands
description: Use when adding, changing or fixing a command in an Onimaru plugin, such as /pay, /home or /kit give, including its arguments, subcommands, tab completion, permissions, usage or error messages, or replacing onCommand, CommandExecutor, BasicCommand or Brigadier code.
---

# Onimaru commands

You say what a command takes and what it does. Onimaru offers words while the player types, checks everything, and explains mistakes with a click that fixes them. Your code only runs with good input, so never check for missing words, offline players or bad numbers yourself.

## Example

```java
/** Every command of this plugin. No server code, so tests can type them. */
public final class PayCommands {
    private final Bank bank;
    public PayCommands(Bank bank) { this.bank = bank; }

    public Command pay() {
        var who = Arg.otherPlayer("player");                    // keep each Arg in a variable
        var amount = Arg.money("amount", 1, 1_000_000);
        var note = Arg.text("message");
        return Command.of("pay", "Send someone money.").with(who, amount).maybe(note).runs(c -> {
            if (!bank.move(c.viewer().id(), c.get(who).id(), c.get(amount))) { c.deny(Text.of(Job.DANGER, "You don't have that much.")); return; }
            c.success(Text.of(Job.LABEL, "You sent ").plus(Text.name(c.get(who).name(), Shade.AQUA)).plus(Job.LABEL, " ").plus(Job.MONEY, Details.dollars(c.get(amount))).plus(Job.LABEL, "."));
            c.get(who).success(Text.name(c.viewer().name(), Shade.AQUA).plus(Job.LABEL, " sent you ").plus(Job.MONEY, Details.dollars(c.get(amount))).plus(Job.LABEL, c.find(note).map(n -> ": " + n).orElse(".")));
        });
    }
}
```

In `onEnable`, and only there: `onimaru.command(commands.pay(), commands.bank());`. Imports: `onimaru.command.*`, `onimaru.menu.*` (Viewer, Details), `onimaru.message.*` (Receiver, Title), `onimaru.text.*`.

## Arguments

| The player types | Write | You get |
|---|---|---|
| Someone online | `Arg.otherPlayer("player")`, or `Arg.player` when picking yourself is fine | `Viewer`; `.as(Player.class)` in server code |
| A whole number | `Arg.whole("amount", 1, 64)` | `Integer` |
| Money | `Arg.money("price", 1, 1_000_000)` | `Double`, two decimals |
| A length of time, like 10m or 1d12h | `Arg.time("time", Duration.ofDays(30))` | `Duration` |
| One of the plugin's things | `Arg.choice("kit", c -> kits.all(), Kit::name)` | the `Kit` itself |
| One of the player's own things | `Arg.choice("home", c -> homes.of(c.viewer().id()), Home::name).ifNone("You have no homes. Use /sethome first.")` | the `Home` itself |
| One of a list that depends on an earlier argument | `Arg.choice("home", c -> homes.of(c.get(who).id()), Home::name)`, after `who` in `with` | the `Home` itself |
| One of a few words | `Arg.choice("mode", "on", "off")` | `String`, as you wrote it |
| A new name, or someone offline | `Arg.word("name")`, with `.suggest(c -> names)` to offer some | `String` |
| A sentence | `Arg.text("message")`, always last | `String` |

`with(…)` is needed, `maybe(…)` can be left out. `c.get(arg)` reads a needed one, `c.find(arg)` an optional one. Name each argument with a plain lowercase word that fits in "Add the ___". A `choice` is typed in lowercase with `_` for spaces, and its list is read again each time.

## The command

| Want | Write |
|---|---|
| Open a menu | `Command.of("kits", "Pick a kit.").opens(menus.main())` |
| Other names | `.aliases("money")` |
| Only for staff | `.permission("kits.admin")`, and the same name in `plugin.yml` with `default: op`. Others don't see it at all. On a subcommand they get "You don't have permission…" if they type it anyway |
| From the console too | `.console()`, on each subcommand it should work for. Then `c.viewer()` fails there: answer with `c.success`, `c.deny` or `c.caller()`, and check `c.fromConsole()` before using the player |
| /team invite, /team leave | `Command.of("team", "Everything about your team.").sub(Command.of("invite", …)).sub(…)`. Typing only /team lists them. For something else, add `.opens(…)` or `.runs(…)` to it. It can have its own `with(…)` and `maybe(…)` too. Its permission counts for everything inside it |
| Everyone online | `c.players()` |
| A list as the answer | `c.viewer().tell(Text.of(Job.LABEL, "Your homes:"), lines)` |

- **Descriptions are one short sentence**: "Send someone money." Players see them in the list and while typing.
- **One command per plugin** with subcommands for the rest, except for things players do all day, like /pay and /home.
- **Removing or resetting something for good asks first**: open a confirm menu (onimaru:menus) or use `ask` with a chat button (onimaru:messages). In the button, check again, with `v.may("homes.admin")` for staff. The console can't click, so there it happens at once: `if (c.fromConsole())`.
- **Suggestions are read on every letter typed.** Use what's in memory, never a file or a database.
- What only you can know still needs an answer from you: not enough money, a full inventory, a cooldown. Say it with `c.deny`.

Commands that used to be in `plugin.yml` or `onCommand` move here: delete the old entry and class, keep the names and permissions.

## Test and look

```java
var steve = new PretendPlayer("Steve").online(alex).allow("kits.admin");
steve.type(commands.pay(), "/pay Alex 50");
assertEquals(List.of("Alex"), steve.suggestions(commands.pay(), "/pay a"));
steve.type(commands.pay(), "/pay Alxe 50");
assertEquals("\"Alxe\" isn't online. Did you mean Alex?", steve.messages().getLast());
studio.shootTyping("pay", steve, commands.pay(), "/pay ");      // chat open, with what the game offers
```

For `.console()` commands: `new PretendConsole().online(alex).type(commands.reload(), "/reload").messages()`.

`type` runs what a player would, and `messages()`, `titles()` and `isOpen()` show what came of it. Test each command once with good input, once per reason of your own to refuse, and look at one picture per command with suggestions. Onimaru's own errors are tested already.

Anything else: unzip the `-sources.jar` files under `libs/onimaru` into `build/`.
