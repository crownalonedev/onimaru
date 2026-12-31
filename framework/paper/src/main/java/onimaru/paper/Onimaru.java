package onimaru.paper;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import onimaru.command.Command;
import onimaru.config.Config;
import onimaru.menu.Icon;
import onimaru.menu.Screen;
import onimaru.menu.Viewer;
import onimaru.message.Receiver;
import onimaru.sound.Cue;
import onimaru.sound.SoundSet;
import onimaru.text.Shade;
import onimaru.text.Text;
import onimaru.text.Theme;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** The framework inside one plugin. Start it once in {@code onEnable} and keep it. */
public final class Onimaru {
    private final JavaPlugin plugin;
    private final Items items;
    private final Map<UUID, OpenMenu> menus = new HashMap<>();
    private Theme theme = Theme.standard();
    private SoundSet sounds = SoundSet.soft();
    private Text tag;
    private final Map<UUID, Object> bars = new ConcurrentHashMap<>();
    private final Overlay overlay = new Overlay(this);
    private final Asking asking = new Asking(this);
    private final Packs packs = new Packs(this);
    private final Animations animations = new Animations(this);

    private Onimaru(JavaPlugin plugin) { this.plugin = plugin; items = new Items(this); }

    public static Onimaru start(JavaPlugin plugin) {
        var onimaru = new Onimaru(plugin);
        plugin.getServer().getPluginManager().registerEvents(new Clicks(onimaru), plugin);
        plugin.getServer().getPluginManager().registerEvents(onimaru.overlay, plugin);
        plugin.getServer().getPluginManager().registerEvents(onimaru.asking, plugin);
        plugin.getServer().getPluginManager().registerEvents(onimaru.animations, plugin);
        onimaru.packs.listen();
        plugin.getServer().getScheduler().runTask(plugin, onimaru.animations::check);
        return onimaru;
    }

    /** Changes the colors of every menu and message this plugin shows from now on. */
    public Onimaru theme(Theme theme) { this.theme = theme; items.forget(); overlay.forget(); return this; }

    /** Changes how every menu of this plugin sounds from now on. */
    public Onimaru sounds(SoundSet sounds) { this.sounds = sounds; return this; }

    /** Puts "Name » " in front of this plugin's chat messages. Without it they stand on their own. */
    public Onimaru tag(String name, Shade shade) { tag = Text.tag(name, shade); return this; }

    /** Everyone on the server, whoever that is when something is sent. */
    public Receiver everyone() { return new PaperReceiver(this, () -> plugin.getServer().getOnlinePlayers(), true); }

    /** These players together, such as a team. */
    public Receiver all(Collection<? extends Player> players) { return new PaperReceiver(this, () -> players, false); }

    /** Adds commands to the server. Only works in {@code onEnable}. */
    public Onimaru command(Command... commands) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            for (var command : commands) event.registrar().register(Commanding.node(this, command), command.about(), command.aliases());
        });
        return this;
    }

    /**
     * The plugin's settings, in a file of its folder that the server owner can change. The record made here has the plugin's own values.
     * Mistakes in it are explained in the console, and menus that are open show the new settings after a reload.
     */
    public <T extends Record> Config<T> config(String file, T usual) {
        var unsure = new AtomicBoolean();
        var made = Config.of(plugin.getDataFolder().toPath().resolve(file), usual, icon -> {
            if (packs.waiting(icon)) unsure.set(true);
            return items.problem(icon);
        }, config -> {
            config.problems().forEach(plugin.getLogger()::warning);
            for (var id : List.copyOf(menus.keySet())) if (plugin.getServer().getPlayer(id) instanceof Player player) viewer(player).refresh();
        });
        packs.then(() -> { if (unsure.getAndSet(false)) made.reload(); });        // names that couldn't be checked before those items had loaded
        return made;
    }

    /** Opens a menu, with the opening sound. */
    public void open(Player player, Screen screen) {
        var viewer = viewer(player);
        viewer.open(screen);
        viewer.play(Cue.OPEN);
    }

    public Viewer viewer(Player player) { return new PaperViewer(this, player); }

    /** Every item with its own texture from Nexo, ItemsAdder and Oraxen, such as {@code nexo:ruby}. Empty until they have loaded, a moment after the server started. */
    public List<Icon> customItems() { return packs.all(); }

    /**
     * An animation from {@code src/main/resources/animations}, without the {@code .json}: {@code onimaru.animation("reveal").fill("prize", icon).play(location, player)}.
     * A file with the same name in the plugin's own folder is used instead.
     */
    public Performance animation(String name) { return new Performance(animations, animations.find(name)); }

    /** The command /animation, to play, pause, slow down and jump while making animations. Players need this permission for it. */
    public Command animationTool(String permission) { return new AnimationTool(this).command(permission); }

    /** Text in the menu colors, for places that have no part of their own yet, such as signs and name tags. */
    public Component component(Text text) { return items.text(text); }

    JavaPlugin plugin() { return plugin; }
    Theme theme() { return theme; }
    SoundSet sounds() { return sounds; }
    /** The tag, or null. */
    Text tag() { return tag; }
    /** Which action bar each player has now, so an older one stops coming back. */
    Map<UUID, Object> bars() { return bars; }
    /** The sidebars and boss bars. */
    Overlay overlay() { return overlay; }
    Items items() { return items; }
    /** The items of Nexo, ItemsAdder and Oraxen. */
    Packs packs() { return packs; }
    Animations animations() { return animations; }
    /** The boxes players type in. */
    Asking asking() { return asking; }
    /** The menu each player has open. */
    Map<UUID, OpenMenu> menus() { return menus; }
}
