package onimaru.paper;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import onimaru.menu.Ask;
import onimaru.menu.Screen;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;

/** The boxes players are typing in. */
final class Asking implements Listener {
    /** One box on someone's screen, the menu to go back to, and the items they had put in it. Each works once. */
    record Shown(Ask<?> ask, Ask.Box box, Screen back, int page, Map<Integer, ItemStack> things) { }
    /** Puts a box on the screen. The text is null when they cancel. */
    interface Display { void show(Player player, Ask.Box box, Consumer<String> answer); }

    private final Onimaru onimaru;
    private final Map<UUID, Shown> shown = new HashMap<>();
    /** Tests use another one, because the pretend server has no boxes. */
    Display display = this::dialog;

    Asking(Onimaru onimaru) { this.onimaru = onimaru; }

    void ask(Player player, Ask<?> ask, Screen back, int page, Map<Integer, ItemStack> things) {
        var box = ask.box(null, null);
        forget(player);
        show(player, new Shown(ask, box, back, page, things));
    }

    /** After something else took its place. */
    private void forget(Player player) {
        var before = shown.remove(player.getUniqueId());
        if (before != null) new PaperViewer(onimaru, player).hand(before.things.values());
    }

    private void show(Player player, Shown now) {
        shown.put(player.getUniqueId(), now);
        display.show(player, now.box, typed -> {
            if (!onimaru.plugin().isEnabled()) return;
            if (player.getServer().isPrimaryThread()) answer(player, now, typed);
            else player.getServer().getScheduler().runTask(onimaru.plugin(), () -> answer(player, now, typed));
        });
    }

    private void answer(Player player, Shown now, String typed) {
        if (shown.get(player.getUniqueId()) != now) return;
        var viewer = new PaperViewer(onimaru, player, now);
        try {
            Runnable then;
            if (typed == null) then = () -> now.ask.canceled(viewer);
            else try { then = now.ask.read(viewer, PaperCaller.of(onimaru, player), typed); } catch (IllegalArgumentException wrong) {
                show(player, new Shown(now.ask, now.ask.box(wrong.getMessage(), typed), now.back, now.page, now.things));
                viewer.play(Cue.DENY);
                return;
            }
            shown.remove(player.getUniqueId());
            then.run();
            if (!viewer.moved() && now.back != null) viewer.back();
            viewer.release();
            if (!viewer.played()) viewer.play(typed == null ? Cue.BACK : Cue.CLICK);
        } catch (RuntimeException problem) {
            shown.remove(player.getUniqueId());
            onimaru.plugin().getLogger().log(Level.SEVERE, "The box \"" + now.box.title().plain() + "\" failed for " + player.getName(), problem);
            viewer.undoTake();
            viewer.release();
            viewer.deny(Text.of(Job.DANGER, "Something went wrong. Please tell the server staff."));
        }
    }

    private void dialog(Player player, Ask.Box box, Consumer<String> answer) { player.showDialog(dialog(onimaru.items()::text, box, answer)); }

    /** The game's own box. */
    static Dialog dialog(Function<Text, Component> words, Ask.Box box, Consumer<String> answer) {
        var once = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofHours(1)).build();
        var body = new ArrayList<DialogBody>();
        if (box.about() != null) body.add(DialogBody.plainMessage(words.apply(box.about())));
        if (box.wrong() != null) body.add(DialogBody.plainMessage(words.apply(box.wrong())));
        var input = DialogInput.text("answer", words.apply(box.label())).initial(box.start()).maxLength(box.most()).build();
        var yes = ActionButton.builder(words.apply(box.button())).action(DialogAction.customClick((view, who) -> { var typed = view.getText("answer"); answer.accept(typed == null ? "" : typed); }, once)).build();
        var no = ActionButton.builder(words.apply(box.cancel())).action(DialogAction.customClick((view, who) -> answer.accept(null), once)).build();       // Escape does this too
        return Dialog.create(b -> b.empty().base(DialogBase.builder(words.apply(box.title())).pause(false).body(body).inputs(List.of(input)).build()).type(DialogType.confirmation(yes, no)));
    }

    /** Another menu takes the place of the box on their screen, so no answer will come. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void open(InventoryOpenEvent event) { forget((Player) event.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void death(PlayerDeathEvent event) {
        var before = shown.remove(event.getEntity().getUniqueId());
        if (before != null) Clicks.drop(event, before.things.values());
    }

    /** The server saves their inventory after this. */
    @EventHandler void quit(PlayerQuitEvent event) { forget(event.getPlayer()); }

    @EventHandler void disable(PluginDisableEvent event) {
        if (event.getPlugin() != onimaru.plugin()) return;
        for (var id : List.copyOf(shown.keySet())) if (event.getPlugin().getServer().getPlayer(id) instanceof Player player) { forget(player); player.closeDialog(); }
    }
}
