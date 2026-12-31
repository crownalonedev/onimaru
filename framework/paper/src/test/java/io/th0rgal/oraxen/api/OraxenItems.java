package io.th0rgal.oraxen.api;

import onimaru.paper.FakeItems;
import org.bukkit.inventory.ItemStack;
import io.th0rgal.oraxen.items.ItemBuilder;

/** Stands in for the real one in tests, with the same names. */
public final class OraxenItems {
    public static ItemBuilder getItemById(String id) { return FakeItems.MODELS.containsKey(id) ? new ItemBuilder(id) : null; }
    public static String getIdByItem(ItemStack item) { return FakeItems.name(item); }
    public static String getIdByItem(ItemBuilder item) { return null; }
    public static java.util.Set<String> getNames() { return FakeItems.MODELS.keySet(); }
}
