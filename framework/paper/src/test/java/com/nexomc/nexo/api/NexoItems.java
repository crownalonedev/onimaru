package com.nexomc.nexo.api;

import onimaru.paper.FakeItems;
import org.bukkit.inventory.ItemStack;
import com.nexomc.nexo.items.ItemBuilder;

/** Stands in for the real one in tests, with the same names. */
public final class NexoItems {
    public static ItemBuilder itemFromId(String id) { return FakeItems.MODELS.containsKey(id) ? new ItemBuilder(id) : null; }
    public static String idFromItem(ItemStack item) { return FakeItems.name(item); }
    public static String idFromItem(ItemBuilder item) { return null; }
    public static java.util.Set<String> itemNames() { return FakeItems.MODELS.keySet(); }
}
