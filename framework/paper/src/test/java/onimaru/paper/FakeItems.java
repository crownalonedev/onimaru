package onimaru.paper;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.TreeMap;

/** The items the stand-ins for Nexo, ItemsAdder and Oraxen have, by name and with the model each shows. */
public final class FakeItems {
    public static final Map<String, String> MODELS = new TreeMap<>();
    private static final NamespacedKey ID = new NamespacedKey("fake", "id");

    public static ItemStack make(String id) {
        if (!MODELS.containsKey(id)) return null;
        var item = new ItemStack(Material.EMERALD);
        item.editMeta(m -> { m.itemName(Component.text("Shiny " + id)); m.getPersistentDataContainer().set(ID, PersistentDataType.STRING, id); });
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key(MODELS.get(id)));
        return item;
    }

    public static String name(ItemStack item) { return item == null || !item.hasItemMeta() ? null : item.getItemMeta().getPersistentDataContainer().get(ID, PersistentDataType.STRING); }
}
