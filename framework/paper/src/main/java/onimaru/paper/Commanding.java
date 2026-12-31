package onimaru.paper;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import onimaru.command.Command;
import onimaru.text.Job;
import onimaru.text.Text;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/** Hands commands to the server. Everything after the name goes to {@link Command} as one text, so it can explain mistakes better than the game does. */
final class Commanding {
    private Commanding() { }

    static LiteralCommandNode<CommandSourceStack> node(Onimaru onimaru, Command command) {
        var root = Commands.literal(command.name()).requires(s -> command.permission() == null || s.getSender().hasPermission(command.permission()))
            .executes(c -> run(onimaru, command, c.getSource().getSender(), command.name()));
        if (!command.takesWords()) return root.build();
        // The game writes < and > around this name when it has nothing to suggest.
        var hint = String.join("> <", command.names());
        return root.then(Commands.argument(hint, StringArgumentType.greedyString())
            .suggests((c, typed) -> CompletableFuture.completedFuture(suggest(onimaru, command, c.getSource().getSender(), typed)))
            .executes(c -> run(onimaru, command, c.getSource().getSender(), command.name() + " " + StringArgumentType.getString(c, hint)))).build();
    }

    private static int run(Onimaru onimaru, Command command, CommandSender sender, String line) {
        var caller = PaperCaller.of(onimaru, sender);
        try { command.run(caller, line); } catch (RuntimeException problem) {
            onimaru.plugin().getLogger().log(Level.SEVERE, "/" + line + " failed for " + sender.getName(), problem);
            caller.receiver().deny(Text.of(Job.DANGER, "Something went wrong. Please tell the server staff."));
        }
        return com.mojang.brigadier.Command.SINGLE_SUCCESS;
    }

    /** Keeps the best word first. The game's own builder would sort them by letter. */
    private static Suggestions suggest(Onimaru onimaru, Command command, CommandSender sender, SuggestionsBuilder typed) {
        var range = StringRange.between(typed.getInput().lastIndexOf(' ') + 1, typed.getInput().length());
        var out = new ArrayList<Suggestion>();
        try {
            for (var s : command.suggest(PaperCaller.of(onimaru, sender), command.name() + " " + typed.getRemaining()))
                out.add(new Suggestion(range, s.word(), s.about().isEmpty() ? null : MessageComponentSerializer.message().serialize(onimaru.component(Text.of(Job.LABEL, s.about())))));
        } catch (RuntimeException problem) { onimaru.plugin().getLogger().log(Level.SEVERE, "Suggestions for /" + command.name() + " failed", problem); }
        return new Suggestions(range, out);
    }
}
