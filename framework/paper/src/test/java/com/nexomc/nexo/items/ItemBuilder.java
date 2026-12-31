package com.nexomc.nexo.items;

/** Stands in for the real one in tests. */
public class ItemBuilder {
    private final String id;
    public ItemBuilder(String id) { this.id = id; }
    public org.bukkit.inventory.ItemStack build() { return onimaru.paper.FakeItems.make(id); }
}
