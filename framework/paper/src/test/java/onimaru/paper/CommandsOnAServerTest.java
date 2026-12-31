package onimaru.paper;

import com.mojang.brigadier.CommandDispatcher;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.command.*;
import onimaru.menu.*;
import onimaru.text.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CommandsOnAServerTest {
    static final List<String> RAN = new ArrayList<>();

    public static class Pay extends JavaPlugin {
        @Override public void onEnable() {
            var who = Arg.otherPlayer("player");
            var amount = Arg.whole("amount", 1, 1_000);
            Onimaru.start(this).tag("Pay", Shade.GREEN).command(
                Command.of("pay", "Send someone coins.").aliases("give").with(who, amount).runs(c -> RAN.add(c.viewer().name() + " " + c.get(who).as(org.bukkit.entity.Player.class).getName() + " " + c.get(amount))),
                Command.of("reload", "Read the files again.").permission("pay.admin").console().runs(c -> RAN.add("reload")),
                Command.of("menu", "Open the menu.").opens(v -> Menu.main("Test").item(Button.of("stone").name("One", Shade.AQUA)).build()),
                Command.of("crash", "Break.").runs(c -> { throw new IllegalStateException("oops"); }));
        }
    }

    ServerMock server;
    PlayerMock steve, alex;

    @BeforeEach void start() { RAN.clear(); server = MockBukkit.mock(); MockBukkit.load(Pay.class); steve = server.addPlayer("Steve"); alex = server.addPlayer("Alex"); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    static String words(Component c) { return c == null ? null : PlainTextComponentSerializer.plainText().serialize(c); }

    @Test void runs() {
        steve.performCommand("pay Alex 1k");
        steve.performCommand("give alex 5");
        assertEquals(List.of("Steve Alex 1000", "Steve Alex 5"), RAN);
    }

    @Test void explainsMistakes() {
        steve.performCommand("pay Alxe 5");
        assertEquals("Pay » \"Alxe\" isn't online. Did you mean Alex?", words(steve.nextComponentMessage()));
        steve.performCommand("pay");
        assertEquals("Pay » Add the player: /pay <player> <amount>", words(steve.nextComponentMessage()));
        assertFalse(steve.getHeardSounds().isEmpty());
        assertEquals(List.of(), RAN);
    }

    /** What the game would offer. The pretend server can't do this itself. */
    List<String> offers(Command command, String typed) {
        var onimaru = Onimaru.start(MockBukkit.createMockPlugin());
        var source = (CommandSourceStack) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{CommandSourceStack.class}, (p, m, a) -> m.getName().equals("getSender") ? steve : null);
        var game = new CommandDispatcher<CommandSourceStack>();
        game.getRoot().addChild(Commanding.node(onimaru, command));
        return game.getCompletionSuggestions(game.parse(typed, source)).join().getList().stream().map(s -> s.apply(typed)).toList();
    }

    @Test void offersWordsBestFirst() {
        var pay = Command.of("pay", "Send someone coins.").with(Arg.otherPlayer("player"), Arg.whole("amount", 5, 1_000));
        assertEquals(List.of("pay Alex"), offers(pay, "pay "));
        assertEquals(List.of("pay Alex"), offers(pay, "pay al"));
        assertEquals(List.of("pay Alex 5", "pay Alex 10", "pay Alex 100", "pay Alex 1000"), offers(pay, "pay Alex "));
        assertEquals(List.of("buy diamond", "buy block_of_diamond"), offers(Command.of("buy", "Buy.").with(Arg.choice("item", "Block of Diamond", "Diamond", "Obsidian")), "buy dia"));
    }

    @Test void hiddenPlayersStayHidden() {
        steve.hidePlayer(MockBukkit.createMockPlugin(), alex);
        assertEquals(List.of(), offers(Command.of("pay", "Pay.").with(Arg.otherPlayer("player")), "pay "));
        steve.performCommand("pay Alex 5");
        assertEquals("Pay » \"Alex\" isn't online.", words(steve.nextComponentMessage()));
    }

    @Test void permissions() {
        try { steve.performCommand("reload"); } catch (RuntimeException unknown) { /* the pretend server throws for commands a player can't see */ }
        assertEquals(List.of(), RAN);
        steve.setOp(true);
        steve.performCommand("reload");
        assertEquals(List.of("reload"), RAN);
    }

    @Test void theConsole() {
        server.dispatchCommand(server.getConsoleSender(), "reload");
        assertEquals(List.of("reload"), RAN);
        server.dispatchCommand(server.getConsoleSender(), "pay Alex 5");
        assertEquals("Pay » Only players can use /pay.", words(server.getConsoleSender().nextComponentMessage()));
    }

    @Test void opensMenus() {
        steve.performCommand("menu");
        assertEquals("Test", words(steve.getOpenInventory().title()));
    }

    @Test void aCrashIsLoggedAndExplained() {
        steve.performCommand("crash");
        assertEquals("Pay » Something went wrong. Please tell the server staff.", words(steve.nextComponentMessage()));
    }
}
