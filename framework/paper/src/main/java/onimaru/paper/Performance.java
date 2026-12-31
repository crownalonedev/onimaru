package onimaru.paper;

import onimaru.animation.Animation;
import onimaru.animation.Ending;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** An animation that's about to be played. */
public final class Performance {
    private final Animations animations;
    private final Animation animation;
    private final Map<String, Object> values = new LinkedHashMap<>();
    private Consumer<Ending> over = ending -> { };
    private boolean loop;

    Performance(Animations animations, Animation animation) { this.animations = animations; this.animation = animation; }

    /** Fills in {@code {name}}: an Icon, a Thing, an ItemStack or a name such as "diamond" for an item, a name for a block, and a Text, plain words or the item itself for a text, which then shows its name. */
    public Performance fill(String name, Object value) {
        values.put(name, value instanceof ItemStack item ? animations.thing(item) : value);
        return this;
    }

    /** Starts again at the end, until it's canceled. */
    public Performance loop() { loop = true; return this; }

    /** Runs once when it's over, however that happens. Give rewards before it starts instead: a player can leave halfway. */
    public Performance whenOver(Consumer<Ending> run) { over = over.andThen(run); return this; }

    /** A place this many blocks in front of a player, looking back at them, so they see the front of it. */
    public static Location inFrontOf(Player player, double blocks) {
        var look = player.getLocation();
        look.setPitch(0);
        var where = look.clone().add(look.getDirection().multiply(blocks));
        where.setYaw(look.getYaw() + 180);
        return where;
    }

    /** How many blocks in front of a player it should be, so they see all of it: 3 for small ones. Fill in everything first. */
    public double distance() { return animation.fill(values).distance(); }

    /** Only this player sees and hears it, right in front of them and far enough away to see all of it. */
    public Playback playInFrontOf(Player player) { return play(inFrontOf(player, distance()), player); }

    /** Only these players see and hear it. It ends when they have all left the server. {@code where} is the middle of its floor, and it faces the way that looks. */
    public Playback play(Location where, Player... players) { return play(where, List.of(players)); }
    public Playback play(Location where, Collection<? extends Player> players) { return animations.play(animation.fill(values), where, players, 0, loop, over); }

    /** Everyone this many blocks around sees and hears it, also when they come closer later. */
    public Playback playNearby(Location where, double blocks) {
        if (!(blocks > 0)) throw new IllegalArgumentException("Nearby must be more than 0 blocks.");
        return animations.play(animation.fill(values), where, List.of(), blocks, loop, over);
    }
}
