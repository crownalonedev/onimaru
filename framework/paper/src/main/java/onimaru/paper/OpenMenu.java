package onimaru.paper;

import onimaru.menu.Look;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.text.Text;
import onimaru.text.Theme;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** One open menu. */
final class OpenMenu implements InventoryHolder {
    /** How long a button that just changed ignores clicks, because the player may still have been aiming at the old one. */
    private static final long SETTLE_NANOS = 150_000_000;

    final Onimaru onimaru;
    Screen screen;
    Menu menu;
    int page;
    Inventory inventory;
    boolean busy, ticking, stale;
    private final Theme theme;
    private final Map<Integer, Long> changed = new HashMap<>();

    OpenMenu(Onimaru onimaru, Screen screen, Menu menu, int page) { this.onimaru = onimaru; theme = onimaru.theme(); this.screen = screen; this.menu = menu; this.page = page; }

    void fill() { menu.look(page).slots().forEach((slot, look) -> inventory.setItem(slot, onimaru.items().item(look))); }

    /** What is in the open slots now, by slot. */
    Map<Integer, ItemStack> things() {
        var out = new TreeMap<Integer, ItemStack>();
        for (int slot : menu.look(page).open()) { var item = inventory.getItem(slot); if (item != null && !item.isEmpty()) out.put(slot, item); }
        return out;
    }

    /** The same, taken out. */
    Map<Integer, ItemStack> empty() {
        var out = new TreeMap<Integer, ItemStack>();
        things().forEach((slot, item) -> { out.put(slot, item.clone()); inventory.setItem(slot, null); });
        return out;
    }

    /** Shows a newer version in the same window. Only works when the title, size, colors and open slots are the same. */
    boolean update(Screen from, Menu next, int nextPage) {
        var before = menu.look(page);
        var after = next.look(nextPage);
        if (theme != onimaru.theme() || before.rows() != after.rows() || !before.title().equals(after.title()) || !before.open().equals(after.open())) return false;
        after.slots().forEach((slot, look) -> {
            var old = before.slots().get(slot);
            if (look.equals(old)) return;
            inventory.setItem(slot, onimaru.items().item(look));
            if (old == null || !name(old).equals(name(look))) changed.put(slot, System.nanoTime());
        });
        screen = from;
        menu = next;
        page = nextPage;
        return true;
    }

    private static Text name(Look.Slot slot) { return slot.lines().isEmpty() ? Text.BLANK : slot.lines().getFirst(); }

    boolean settled(int slot) {
        var when = changed.get(slot);
        return when == null || System.nanoTime() - when > SETTLE_NANOS;
    }

    @Override public Inventory getInventory() { return inventory; }
}
