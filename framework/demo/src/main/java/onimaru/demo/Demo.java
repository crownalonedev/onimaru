package onimaru.demo;

import onimaru.command.Command;
import onimaru.menu.Viewer;
import onimaru.paper.Onimaru;
import onimaru.paper.Performance;
import onimaru.sound.SoundSet;
import onimaru.text.Shade;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** The example plugin on a real server. Balances last until the server stops. */
public final class Demo extends JavaPlugin {
    private record Prize(String id, String name) { }
    private static final List<Prize> PRIZES = List.of(new Prize("netherite_sword", "Netherite Sword"), new Prize("diamond", "Diamond"), new Prize("totem_of_undying", "Totem of Undying"), new Prize("enchanted_golden_apple", "Golden Apple"));

    private final Map<UUID, Shop> shops = new HashMap<>();
    private Onimaru onimaru;
    private SoundSet sounds = SoundSet.soft();

    @Override public void onEnable() {
        onimaru = Onimaru.start(this).tag("Demo", Shade.ORANGE);
        var textures = new TextureMenus(onimaru::customItems);
        var commands = new DemoCommands(this::shop, textures, (time, run) -> getServer().getScheduler().runTaskLater(this, run, time.toSeconds() * 20));
        var screens = new ScreenMenus(this::shop, () -> getServer().getOnlinePlayers().size());
        onimaru.everyone().sidebar(screens::sidebar);
        onimaru.everyone().bar("boss", screens::boss);
        onimaru.command(onimaru.animationTool("onimarudemo.animations"));
        onimaru.command(commands.all(new SoundMenus(() -> sounds, set -> onimaru.sounds(sounds = set)).main(), new MessageMenus(onimaru.everyone()).main(), screens.main(), new AnimationMenus(this::play).main()).toArray(Command[]::new));
    }

    /** Far enough in front of them to see all of it, and looking at them. */
    private void play(Viewer viewer, String name, boolean everyone, double speed) {
        var player = viewer.as(Player.class);
        var show = onimaru.animation(name);
        if (name.equals("crate")) { var prize = PRIZES.get(ThreadLocalRandom.current().nextInt(PRIZES.size())); show.fill("prize", prize.id()).fill("name", prize.name()); }
        if (name.equals("sunset_cut")) show.fill("sword", "iron_sword").fill("name", "Sunsplitter");
        if (name.equals("level_up")) show.fill("level", player.getLevel() + 1);
        var where = Performance.inFrontOf(player, show.distance());
        (everyone ? show.playNearby(where, 32) : show.play(where, player)).speed(speed);
    }

    private Shop shop(Viewer viewer) { return shops.computeIfAbsent(viewer.id(), id -> new Shop(new PlayerBag(getServer(), id))); }
}
