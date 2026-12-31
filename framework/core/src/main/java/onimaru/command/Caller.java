package onimaru.command;

import onimaru.menu.Viewer;
import onimaru.message.Receiver;

import java.util.List;

/** Whoever typed a command: a player, or the server's console. */
public interface Caller {
    /** Where answers go. */
    Receiver receiver();
    /** The player, or null for the console. */
    Viewer viewer();
    /** Whether they have this permission. The console has all of them. */
    boolean may(String permission);
    /** The players online that this one can see, with the caller too if it's a player. */
    List<Viewer> players();
}
