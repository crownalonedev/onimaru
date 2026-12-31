package onimaru.menu;

import onimaru.message.Receiver;

import java.util.List;
import java.util.UUID;

/** One player, without tying menus and messages to a server. */
public interface Viewer extends Receiver {
    UUID id();
    String name();
    /** Whether they have this permission right now. */
    boolean may(String permission);

    void open(Screen screen);
    /** Draws the open menu again, for example after a price changed. */
    void refresh();
    /** Goes to another page of the open menu, counting from 0. */
    void turnTo(int page);
    void close();
    /** Asks them to type something. Their menu makes room for the box and comes back after it. Items they put in it wait safely: {@link #take} them once there is an answer, not before. */
    void ask(Ask<?> ask);

    /** What they have put in the open menu so far. While they type an answer, it's still what they put in the menu they came from. */
    List<Thing> things();
    /** Takes all of that out of the menu, and out of their hands. From here on it's yours: pay for it, keep it, or {@link #give} it back. */
    List<Thing> take();
    /** Whether {@link #give} would work for all of this together: the server has every item, and there is room in their inventory. Ask before they pay. */
    boolean fits(List<Thing> things);
    default boolean fits(Thing... things) { return fits(List.of(things)); }
    /** Whether the server has this item, so a player can get it. */
    boolean exists(Icon icon);
    /** Why {@link #give} wouldn't work for all of this together, as a sentence to show them, or null when it would. Ask before they pay. */
    default String whyNot(List<Thing> things) {
        for (var thing : things) if (!exists(thing.icon())) return "This server doesn't have " + thing.icon().title() + ". Please tell the server staff.";
        return fits(things) ? null : "Make some room in your inventory first.";
    }
    default String whyNot(Thing... things) { return whyNot(List.of(things)); }
    /** Puts items in their inventory. What doesn't fit falls at their feet, where only they can pick it up. Throws when the server doesn't have one of them, and then nothing is given. */
    void give(List<Thing> things);
    default void give(Thing... things) { give(List.of(things)); }

    /** The server's own player, such as {@code as(Player.class)}. */
    <T> T as(Class<T> type);
}
