package onimaru.paper;

import onimaru.animation.AnimationMistakes;
import onimaru.command.Arg;
import onimaru.command.Call;
import onimaru.command.Command;
import onimaru.text.Job;
import onimaru.text.Text;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** The command to look at animations while making them. It works on what it played itself and on what the plugin plays: whatever the player saw start last. */
final class AnimationTool {
    /** What someone looked at last. */
    private static final class Mine { String name; Playback now, own; }

    private final Onimaru onimaru;
    private final Map<UUID, Mine> players = new HashMap<>();
    private boolean telling;

    AnimationTool(Onimaru onimaru) { this.onimaru = onimaru; }

    Command command(String permission) {
        var which = Arg.choice("animation", c -> onimaru.animations().names(), n -> n).ifNone("This plugin has no animations yet. They go in src/main/resources/animations.");
        var speed = Arg.choice("speed", "1", "0.5", "0.25", "0.1");
        var tick = Arg.whole("tick", 0, 12_000);
        return Command.of("animation", "Look at the animations of this plugin.").permission(permission)
            .sub(Command.of("play", "Play one in front of you.").with(which).runs(c -> { var mine = mine(c); mine.name = c.get(which); start(c, mine); }))
            .sub(Command.of("pause", "Hold what you see where it is, or go on.").runs(c -> {
                var mine = mine(c);
                if (!running(c, mine)) return;
                if (mine.now.paused()) mine.now.resume(); else mine.now.pause();
                tell(c, mine.now.name() + (mine.now.paused() ? " is paused." : " goes on."));
            }))
            .sub(Command.of("slow", "Change how fast animations play for you.").with(speed).runs(c -> {
                var mine = mine(c);
                double wanted = Double.parseDouble(c.get(speed));
                onimaru.animations().speeds.put(c.viewer().id(), wanted);
                if (sees(c, mine)) mine.now.speed(wanted); else if (mine.name != null) start(c, mine);
                tell(c, wanted == 1 ? "Playing at normal speed." : "Playing at " + shown(wanted) + " of normal speed, until you set it to 1.");
            }))
            .sub(Command.of("jump", "Go to a tick and hold there.").with(tick).runs(c -> {
                var mine = mine(c);
                if (!sees(c, mine)) { if (mine.name == null) { none(c); return; } if (!start(c, mine)) return; }
                mine.now.jump(c.get(tick));
                mine.now.pause();
                tell(c, mine.now.name() + " is at tick " + mine.now.tick() + " of " + mine.now.length() + ". Use /animation pause to go on.");
            }))
            .sub(Command.of("stop", "Take what you see away.").runs(c -> { var mine = mine(c); if (running(c, mine)) { mine.now.cancel(); tell(c, mine.now.name() + " is gone."); } }));
    }

    private Mine mine(Call call) { return players.computeIfAbsent(call.viewer().id(), id -> new Mine()); }

    /** Finds what they see now, also when the plugin started it. */
    private boolean sees(Call call, Mine mine) {
        var now = onimaru.animations().seenBy(call.viewer().id());
        if (now == null) return false;
        mine.now = now;
        keepTelling();
        return true;
    }

    private void none(Call call) { call.deny(Text.of(Job.DANGER, "You don't see an animation now. Use /animation play first.")); }
    private boolean running(Call call, Mine mine) { if (sees(call, mine)) return true; none(call); return false; }
    private void tell(Call call, String words) { call.success(Text.of(Job.LABEL, words)); }

    private boolean start(Call call, Mine mine) {
        if (mine.own != null) mine.own.cancel();                            // never what the plugin plays
        var player = call.as(Player.class);
        try {
            var show = onimaru.animation(mine.name);
            onimaru.animations().find(mine.name).preview().forEach(show::fill);
            mine.now = mine.own = show.playInFrontOf(player);
        } catch (AnimationMistakes mistakes) {
            mistakes.problems().stream().limit(5).forEach(p -> call.deny(Text.of(Job.DANGER, p)));
            return false;
        }
        keepTelling();
        return true;
    }

    private static String shown(double speed) { return String.format(Locale.US, "%.0f%%", speed * 100); }

    /** The tick it's at, above the hotbar. */
    private void keepTelling() {
        if (telling) return;
        telling = true;
        onimaru.plugin().getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
            boolean any = false;
            for (var entry : players.entrySet()) {
                var mine = entry.getValue();
                if (mine.now == null || !mine.now.playing() || !(onimaru.plugin().getServer().getPlayer(entry.getKey()) instanceof Player player)) continue;
                any = true;
                onimaru.viewer(player).actionBar(Text.of(Job.LABEL, mine.now.name() + ", tick ").plus(Job.VALUE, String.valueOf(mine.now.tick())).plus(Job.LABEL, " of " + mine.now.length() + (mine.now.speed() == 1 ? "" : ", " + shown(mine.now.speed()) + " speed") + (mine.now.paused() ? ", paused" : "")));
            }
            if (any) return;
            telling = false;
            task.cancel();
        }, 1, 2);
    }
}
