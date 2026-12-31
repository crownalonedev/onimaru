package onimaru.paper;

import onimaru.menu.Click;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Text;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.logging.Level;

/** Keeps every item where it is, except in open slots, and runs the button that was clicked. */
record Clicks(Onimaru onimaru) implements Listener {
    @EventHandler(priority = EventPriority.LOW)
    void click(InventoryClickEvent event) {
        var open = ours(event);
        if (open == null) return;
        if (moves(event, open)) return;
        event.setCancelled(true);
        int slot = event.getRawSlot();                                       // the menu comes first, then the player's own items
        if (slot < 0 || slot >= open.inventory.getSize() || !(event.getWhoClicked() instanceof Player player)) return;
        var kind = switch (event.getClick()) {
            case LEFT -> Click.Kind.LEFT;
            case RIGHT -> Click.Kind.RIGHT;
            case SHIFT_LEFT, SHIFT_RIGHT -> Click.Kind.SHIFT;
            default -> null;
        };
        if (kind == null || open.busy || !open.settled(slot)) return;
        var action = open.menu.click(open.page, slot, kind);
        var cue = open.menu.cue(open.page, slot);
        if (action == null) {
            if (cue == Cue.DENY) new PaperViewer(onimaru, player).play(cue);
            return;
        }
        // The server doesn't allow opening or closing menus in the middle of a click, so the action runs a moment later.
        open.busy = true;
        onimaru.plugin().getServer().getScheduler().runTask(onimaru.plugin(), () -> {
            open.busy = false;
            var viewer = new PaperViewer(onimaru, player);
            if (viewer.current() != open) return;
            try {
                action.accept(new Click(viewer, kind, open.page));
                if (!viewer.played() && cue != null) viewer.play(cue);
            } catch (RuntimeException problem) {
                onimaru.plugin().getLogger().log(Level.SEVERE, "A button in the menu \"" + open.menu.look(open.page).title().plain() + "\" failed for " + player.getName(), problem);
                viewer.undoTake();
                viewer.close();
                viewer.tell(Text.of(Job.DANGER, "Something went wrong. Please tell the server staff."));
                viewer.play(Cue.DENY);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    void drag(InventoryDragEvent event) {
        var open = ours(event);
        if (open == null) return;
        var slots = event.getRawSlots().stream().filter(s -> s < open.inventory.getSize()).toList();
        boolean fits = !open.busy && open.menu.look(open.page).open().containsAll(slots) && !open.menu.look(open.page).open().isEmpty();
        if (!fits || !slots.isEmpty() && refused(event.getWhoClicked(), open, event.getOldCursor())) event.setCancelled(true);
        else if (!slots.isEmpty()) changed(event.getWhoClicked(), open);
    }

    /** Whether this click only moves the player's own items, in a menu with open slots. The game then does it as in any chest. */
    private boolean moves(InventoryClickEvent event, OpenMenu open) {
        var free = open.menu.look(open.page).open();
        int slot = event.getRawSlot();
        boolean inMenu = slot >= 0 && slot < open.inventory.getSize(), shift = event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY;
        // A double click gathers the same item from everywhere, buttons included.
        if (free.isEmpty() || open.busy || inMenu && !free.contains(slot) || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) return false;
        var who = event.getWhoClicked();
        if (inMenu) {
            var in = switch (event.getClick()) {
                case NUMBER_KEY -> who.getInventory().getItem(event.getHotbarButton());
                case SWAP_OFFHAND -> who.getInventory().getItemInOffHand();
                case SHIFT_LEFT, SHIFT_RIGHT, DROP, CONTROL_DROP -> null;
                default -> event.getAction() == InventoryAction.PLACE_ONE ? event.getCursor().asOne() : event.getCursor();
            };
            if (refused(who, open, in)) return false;
        } else if (shift) {
            var item = event.getCurrentItem();
            if (item == null || refused(who, open, item)) return false;
            for (int s = 0; s < open.inventory.getSize(); s++) if (!free.contains(s) && item.isSimilar(open.inventory.getItem(s))) return false;       // it would join the button
        }
        if (inMenu || shift) changed(who, open);
        return true;
    }

    /** Whether the menu doesn't want this item. Then the player is told why. */
    private boolean refused(HumanEntity who, OpenMenu open, ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        var why = open.menu.refuses(onimaru.items().thing(item.clone()));
        if (why == null) return false;
        var viewer = new PaperViewer(onimaru, (Player) who);
        viewer.actionBar(Text.of(Job.DANGER, why));
        viewer.play(Cue.DENY);
        return true;
    }

    /** Draws the menu again once the items have moved. */
    private void changed(HumanEntity who, OpenMenu open) {
        if (open.stale) return;
        open.stale = true;
        onimaru.plugin().getServer().getScheduler().runTask(onimaru.plugin(), () -> {
            open.stale = false;
            var viewer = new PaperViewer(onimaru, (Player) who);
            if (viewer.current() != open) return;
            // Bundles can put something in that the checks above didn't see.
            open.things().forEach((slot, item) -> {
                if (open.menu.refuses(onimaru.items().thing(item.clone())) == null) return;
                var out = item.clone();
                open.inventory.setItem(slot, null);
                viewer.hand(List.of(out));
            });
            try { viewer.refresh(); } catch (RuntimeException problem) {
                onimaru.plugin().getLogger().log(Level.SEVERE, "The menu \"" + open.menu.look(open.page).title().plain() + "\" couldn't be drawn again for " + who.getName(), problem);
                viewer.close();
                viewer.deny(Text.of(Job.DANGER, "Something went wrong. Please tell the server staff."));
            }
        });
    }

    /** What someone put in a menu drops with the rest. The menu only closes after the server has counted that, and just before it empties their inventory. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void death(PlayerDeathEvent event) {
        var open = onimaru.menus().get(event.getEntity().getUniqueId());
        if (open != null) drop(event, open.empty().values());
    }

    static void drop(PlayerDeathEvent event, Collection<ItemStack> items) {
        for (var item : items) {
            if (!event.getKeepInventory()) { if (!item.containsEnchantment(Enchantment.VANISHING_CURSE)) event.getDrops().add(item); }
            else event.getEntity().getInventory().addItem(item).values().forEach(left -> event.getEntity().getWorld().dropItem(event.getEntity().getLocation(), left));
        }
    }

    /** Without the plugin nothing would stop players from taking the buttons, so its menus close with it. */
    @EventHandler
    void disable(PluginDisableEvent event) {
        if (event.getPlugin() == onimaru.plugin()) for (var player : onimaru.plugin().getServer().getOnlinePlayers()) new PaperViewer(onimaru, player).close();
    }

    @EventHandler
    void close(InventoryCloseEvent event) {
        var id = event.getPlayer().getUniqueId();
        var open = onimaru.menus().get(id);
        if (open == null || !open.inventory.equals(event.getInventory())) return;
        onimaru.menus().remove(id);
        new PaperViewer(onimaru, (Player) event.getPlayer()).hand(open.empty().values());
    }

    /** Runs for every click on the server, so it only looks up the player. Asking a chest who holds it copies the whole chest. */
    private OpenMenu ours(InventoryInteractEvent event) {
        var open = onimaru.menus().get(event.getWhoClicked().getUniqueId());
        return open != null && open.inventory.equals(event.getView().getTopInventory()) ? open : null;
    }
}
