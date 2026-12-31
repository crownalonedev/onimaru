package onimaru.paper;

import onimaru.command.Caller;
import onimaru.menu.Viewer;
import onimaru.message.Receiver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;

/** Whoever typed a command on the server. */
record PaperCaller(Onimaru onimaru, CommandSender sender, Receiver receiver, Viewer viewer) implements Caller {
    static PaperCaller of(Onimaru onimaru, CommandSender sender) {
        if (!(sender instanceof Player player)) return new PaperCaller(onimaru, sender, new ConsoleReceiver(onimaru, sender), null);
        var viewer = onimaru.viewer(player);
        return new PaperCaller(onimaru, sender, viewer, viewer);
    }

    @Override public boolean may(String permission) { return sender.hasPermission(permission); }

    /** Without players another plugin hides from this one, so a vanished admin stays a secret. */
    @Override public List<Viewer> players() {
        return sender.getServer().getOnlinePlayers().stream().filter(p -> !(sender instanceof Player me) || me.equals(p) || me.canSee(p))
            .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER)).map(p -> onimaru.viewer(p)).toList();
    }
}
