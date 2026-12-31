package onimaru.paper;

import onimaru.menu.Icon;
import onimaru.menu.Ask;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Thing;
import onimaru.menu.Viewer;
import onimaru.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Level;

final class PaperViewer extends PaperReceiver implements Viewer {
    private final Player player;
    private boolean played, moved;
    private final List<ItemStack> taken = new ArrayList<>();
    /** The box they just answered, or null. */
    private final Asking.Shown from;
    /** Items from the menu before that box, which nobody took yet. */
    private final Map<Integer, ItemStack> waiting = new TreeMap<>();

    PaperViewer(Onimaru onimaru, Player player) { this(onimaru, player, null); }
    PaperViewer(Onimaru onimaru, Player player, Asking.Shown from) { super(onimaru, () -> List.of(player), false); this.player = player; this.from = from; if (from != null) waiting.putAll(from.things()); }

    @Override public UUID id() { return player.getUniqueId(); }
    @Override public String name() { return player.getName(); }
    @Override public boolean may(String permission) { return player.hasPermission(permission); }
    @Override public void open(Screen screen) {
        moved = true;
        var open = current();
        if (open != null) hand(open.empty().values());                  // these belong to the menu that was open, not to the next one
        release();
        var menu = screen.draw(this);
        if (open != null && open.update(screen, menu, 0)) keepLive(open);
        else show(screen, menu, 0, Map.of());
    }

    /** Opens the menu they came from again, on the page they left and with their items in it. */
    void back() {
        var menu = from.back().draw(this);
        var things = Map.copyOf(waiting);
        waiting.clear();
        show(from.back(), menu, Math.max(0, Math.min(menu.pages() - 1, from.page())), things);
    }

    /** Gives back items that waited for an answer, when nothing was done with them. */
    void release() { var things = List.copyOf(waiting.values()); waiting.clear(); hand(things); }

    @Override public void ask(Ask<?> ask) {
        if (!taken.isEmpty()) throw new IllegalStateException("Items were taken before asking. Ask first and take() them in then(...), or they are lost when the player leaves without answering.");
        moved = true;
        var open = current();
        var things = new TreeMap<>(open == null ? waiting : open.empty());
        waiting.clear();
        if (open != null) player.closeInventory();
        onimaru.asking().ask(player, ask, open != null ? open.screen : from != null ? from.back() : null, open != null ? open.page : from != null ? from.page() : 0, things);
    }

    @Override public List<Thing> things() {
        var open = current();
        return (open == null ? waiting : open.things()).values().stream().map(i -> onimaru.items().thing(i.clone())).toList();
    }

    @Override public List<Thing> take() {
        var open = current();
        var items = List.copyOf((open == null ? waiting : open.empty()).values());
        if (open == null) waiting.clear();
        taken.addAll(items);
        return items.stream().map(onimaru.items()::thing).toList();
    }

    @Override public void give(List<Thing> things) {
        var items = things.stream().map(onimaru.items()::stack).toList();    // can fail, and then what was taken still has to come back
        taken.clear();                                                  // the menu has dealt with them, so a crash after this must not give them back too
        hand(items);
    }

    @Override public boolean exists(Icon icon) { try { onimaru.items().stack(Thing.of(icon, 1)); return true; } catch (IllegalArgumentException missing) { return false; } }

    @Override public boolean fits(List<Thing> things) {
        List<ItemStack> items;
        try { items = things.stream().map(onimaru.items()::stack).toList(); } catch (IllegalArgumentException missing) { return false; }
        var slots = player.getInventory().getStorageContents();
        var kinds = new ItemStack[slots.length];
        var amounts = new int[slots.length];
        for (int i = 0; i < slots.length; i++) if (slots[i] != null && !slots[i].isEmpty()) { kinds[i] = slots[i]; amounts[i] = slots[i].getAmount(); }
        for (var item : items) {
            int left = item.getAmount(), most = Math.min(item.getMaxStackSize(), player.getInventory().getMaxStackSize());
            for (int i = 0; i < slots.length && left > 0; i++) if (kinds[i] != null && kinds[i].isSimilar(item)) { int more = Math.clamp(most - amounts[i], 0, left); amounts[i] += more; left -= more; }
            for (int i = 0; i < slots.length && left > 0; i++) if (kinds[i] == null) { kinds[i] = item; amounts[i] = Math.min(most, left); left -= amounts[i]; }
            if (left > 0) return false;
        }
        return true;
    }

    /** Into their inventory, or at their feet. */
    void hand(Collection<ItemStack> items) {
        if (items.isEmpty()) return;
        // While someone is dying their inventory is about to be emptied, after the server already counted what they drop.
        var left = player.isDead() ? items : player.getInventory().addItem(items.stream().map(ItemStack::clone).toArray(ItemStack[]::new)).values();
        for (var item : left) for (int amount = item.getAmount(), most = Math.max(1, item.getMaxStackSize()); amount > 0; amount -= most)
            player.getWorld().dropItem(player.getLocation(), item.asQuantity(Math.min(amount, most))).setOwner(player.getUniqueId());
    }

    /** After a click failed halfway: nobody should lose items to a bug. */
    void undoTake() { hand(taken); taken.clear(); }

    @Override public void refresh() {
        var open = current();
        if (open != null) redraw(open, open.page);
    }

    @Override public void turnTo(int page) {
        var open = current();
        if (open != null) redraw(open, page);
    }

    @Override public void close() { moved = true; release(); if (current() != null) player.closeInventory(); }

    @Override public void play(Sound sound) { played = true; super.play(sound); }

    /** Whether a menu or box was opened or closed since this viewer was made. */
    boolean moved() { return moved; }

    /** Whether anything was played since this viewer was made. */
    boolean played() { return played; }

    @Override public <T> T as(Class<T> type) { return type.cast(player); }

    /** This plugin's menu that the player has open, or null. */
    OpenMenu current() {
        var open = onimaru.menus().get(player.getUniqueId());
        return open != null && open.inventory.equals(player.getOpenInventory().getTopInventory()) ? open : null;
    }

    private void redraw(OpenMenu open, int page) {
        var menu = open.screen.draw(this);
        page = Math.max(0, Math.min(menu.pages() - 1, page));           // the list may have become shorter
        if (open.update(open.screen, menu, page)) keepLive(open);
        else show(open.screen, menu, page, open.empty());
    }

    /** {@code things} are items that were in the open slots of an older version of this menu. */
    private void show(Screen screen, Menu menu, int page, Map<Integer, ItemStack> things) {
        var open = new OpenMenu(onimaru, screen, menu, page);
        var look = menu.look(page);
        open.inventory = player.getServer().createInventory(open, look.rows() * 9, onimaru.items().text(look.title()));
        open.fill();
        var homeless = new ArrayList<ItemStack>();
        things.forEach((slot, item) -> { if (look.open().contains(slot)) open.inventory.setItem(slot, item); else homeless.add(item); });
        hand(homeless);
        if (player.openInventory(open.inventory) == null) { hand(open.empty().values()); return; }       // another plugin said no
        onimaru.menus().put(player.getUniqueId(), open);
        keepLive(open);
    }

    private void keepLive(OpenMenu open) {
        if (open.ticking || !open.menu.live()) return;
        open.ticking = true;
        player.getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
            if (current() == open && open.menu.live()) {
                try { refresh(); return; } catch (RuntimeException problem) { onimaru.plugin().getLogger().log(Level.SEVERE, "The menu \"" + open.menu.look(open.page).title().plain() + "\" couldn't be drawn again", problem); }
            }
            open.ticking = false;
            task.cancel();
        }, 20, 20);
    }
}
