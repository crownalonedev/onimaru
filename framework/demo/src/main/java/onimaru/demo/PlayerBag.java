package onimaru.demo;

import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Objects;
import java.util.UUID;

/** A player's real inventory. Only plain items count, so a named or enchanted sword is never sold by accident. */
record PlayerBag(Server server, UUID player) implements Shop.Bag {
    @Override public int count(Shop.Item item) {
        var plain = stack(item, 1);
        int count = 0;
        for (var here : inventory().getStorageContents()) if (here != null && here.isSimilar(plain)) count += here.getAmount();
        return count;
    }

    @Override public int room(Shop.Item item) {
        var plain = stack(item, 1);
        int room = 0;
        for (var here : inventory().getStorageContents()) {
            if (here == null || here.isEmpty()) room += plain.getMaxStackSize();
            else if (here.isSimilar(plain)) room += Math.max(0, plain.getMaxStackSize() - here.getAmount());
        }
        return room;
    }

    @Override public void add(Shop.Item item, int amount) { inventory().addItem(stack(item, amount)); }
    @Override public void take(Shop.Item item, int amount) { inventory().removeItem(stack(item, amount)); }

    private PlayerInventory inventory() { return Objects.requireNonNull(server.getPlayer(player), "The player left").getInventory(); }
    private static ItemStack stack(Shop.Item item, int amount) { return ItemStack.of(Objects.requireNonNull(Material.matchMaterial(item.id()), item.id()), amount); }
}
