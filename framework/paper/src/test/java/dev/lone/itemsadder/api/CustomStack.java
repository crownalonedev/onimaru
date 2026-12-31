package dev.lone.itemsadder.api;

import onimaru.paper.FakeItems;
import org.bukkit.inventory.ItemStack;

/** Stands in for the real one in tests, with the same names. Its items are called namespace:id. */
public class CustomStack {
    private final String id;
    private CustomStack(String id) { this.id = id; }
    public static CustomStack getInstance(String id) { return FakeItems.MODELS.containsKey(id) ? new CustomStack(id) : null; }
    public static CustomStack byItemStack(ItemStack item) { var id = FakeItems.name(item); return id == null ? null : new CustomStack(id); }
    public static java.util.Set<String> getNamespacedIdsInRegistry() { return FakeItems.MODELS.keySet(); }
    public String getNamespacedID() { return id; }
    public ItemStack getItemStack() { return FakeItems.make(id); }
}
