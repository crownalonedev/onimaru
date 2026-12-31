package onimaru.paper;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import onimaru.menu.Icon;
import onimaru.text.Words;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.logging.Level;

/** Items with their own textures from Nexo, ItemsAdder and Oraxen. None of them is needed to build or run a plugin: they are looked up by name when they are there. */
final class Packs {
    /** What Onimaru needs from one of those plugins. */
    private interface Shelf {
        /** A new one, or null when there is no such item. */
        ItemStack make(String id) throws ReflectiveOperationException;
        /** What an item is called there, or null when it isn't theirs. */
        String name(ItemStack item) throws ReflectiveOperationException;
        Collection<?> names() throws ReflectiveOperationException;
    }
    private interface Opener { Shelf open(ClassLoader loader) throws ReflectiveOperationException; }
    private record Maker(String plugin, String loaded, Opener opener) { }

    /** Says where to save how items look. It doesn't start with "onimaru", because everything that does gets another name inside a plugin. */
    static final String FOLDER = "textures.onimaru";
    private static final Map<String, Maker> MAKERS = new LinkedHashMap<>();
    static {
        MAKERS.put("nexo", new Maker("Nexo", "com.nexomc.nexo.api.events.NexoItemsLoadedEvent", loader -> builders(loader, "com.nexomc.nexo.api.NexoItems", "itemFromId", "idFromItem", "itemNames")));
        MAKERS.put("itemsadder", new Maker("ItemsAdder", "dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent", loader -> {
            var type = loader.loadClass("dev.lone.itemsadder.api.CustomStack");
            Method get = type.getMethod("getInstance", String.class), stack = type.getMethod("getItemStack"), by = type.getMethod("byItemStack", ItemStack.class), id = type.getMethod("getNamespacedID"), all = type.getMethod("getNamespacedIdsInRegistry");
            return new Shelf() {
                @Override public ItemStack make(String name) throws ReflectiveOperationException { var found = get.invoke(null, name); return found == null ? null : (ItemStack) stack.invoke(found); }
                @Override public String name(ItemStack item) throws ReflectiveOperationException { var found = by.invoke(null, item); return found == null ? null : (String) id.invoke(found); }
                @Override public Collection<?> names() throws ReflectiveOperationException { return (Collection<?>) all.invoke(null); }
            };
        }));
        MAKERS.put("oraxen", new Maker("Oraxen", "io.th0rgal.oraxen.api.events.OraxenItemsLoadedEvent", loader -> builders(loader, "io.th0rgal.oraxen.api.OraxenItems", "getItemById", "getIdByItem", "getNames")));
    }

    /** Nexo grew out of Oraxen, so both work the same way under other names. */
    private static Shelf builders(ClassLoader loader, String api, String get, String name, String names) throws ReflectiveOperationException {
        var type = loader.loadClass(api);
        Method find = type.getMethod(get, String.class), build = find.getReturnType().getMethod("build"), of = type.getMethod(name, ItemStack.class), all = type.getMethod(names);
        return new Shelf() {
            @Override public ItemStack make(String id) throws ReflectiveOperationException { var found = find.invoke(null, id); return found == null ? null : (ItemStack) build.invoke(found); }
            @Override public String name(ItemStack item) throws ReflectiveOperationException { return (String) of.invoke(null, item); }
            @Override public Collection<?> names() throws ReflectiveOperationException { return (Collection<?>) all.invoke(null); }
        };
    }

    /** Everything that changes how an item looks, and nothing that makes it count as the real item. */
    private static final Supplier<Set<DataComponentType.Valued<?>>> LOOKS = () -> Set.of(DataComponentTypes.ITEM_MODEL, DataComponentTypes.CUSTOM_MODEL_DATA, DataComponentTypes.DYED_COLOR, DataComponentTypes.POTION_CONTENTS, DataComponentTypes.PROFILE,
        DataComponentTypes.TRIM, DataComponentTypes.BANNER_PATTERNS, DataComponentTypes.BASE_COLOR, DataComponentTypes.MAP_COLOR, DataComponentTypes.FIREWORK_EXPLOSION, DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);

    private final Onimaru onimaru;
    private final Map<String, Shelf> shelves = new HashMap<>();
    private final Set<String> loaded = new HashSet<>(), broken = new HashSet<>();
    /** One of each, because making them is slow. */
    private final Map<String, ItemStack> made = new HashMap<>();

    /** What to do when items have loaded. */
    private final List<Runnable> then = new ArrayList<>();

    Packs(Onimaru onimaru) { this.onimaru = onimaru; }

    void then(Runnable run) { then.add(run); }

    /** They load their items a while after the server started, and again after a reload. */
    void listen() {
        MAKERS.forEach((source, maker) -> {
            var plugin = plugin(source);
            if (plugin == null) return;
            try {
                var type = Class.forName(maker.loaded, false, plugin.getClass().getClassLoader()).asSubclass(Event.class);
                onimaru.plugin().getServer().getPluginManager().registerEvent(type, new Listener() { }, EventPriority.MONITOR, (listener, event) -> {
                    if (!type.isInstance(event)) return;
                    if (onimaru.plugin().getServer().isPrimaryThread()) changed(source);
                    else onimaru.plugin().getServer().getScheduler().runTask(onimaru.plugin(), () -> changed(source));
                }, onimaru.plugin());
            } catch (ReflectiveOperationException | LinkageError problem) { broken(source, problem); }
        });
    }

    private void changed(String source) {
        loaded.add(source);
        made.clear();
        onimaru.items().forget();
        then.forEach(Runnable::run);
        for (var open : Map.copyOf(onimaru.menus()).entrySet()) if (onimaru.plugin().getServer().getPlayer(open.getKey()) instanceof Player player) try {
            open.getValue().fill();                          // the same buttons can look different now
            onimaru.viewer(player).refresh();                // and there can be other ones
        } catch (RuntimeException problem) { onimaru.plugin().getLogger().log(Level.SEVERE, "A menu couldn't be drawn again for " + player.getName(), problem); }
        var folder = System.getProperty(FOLDER);
        if (folder != null) try { save(source, Path.of(folder)); } catch (IOException | RuntimeException problem) { onimaru.plugin().getLogger().warning("The looks of " + MAKERS.get(source).plugin + "'s items couldn't be saved for pictures: " + problem.getMessage()); }
    }

    private Plugin plugin(String source) { return onimaru.plugin().getServer().getPluginManager().getPlugin(MAKERS.get(source).plugin); }

    /** What it offers, or null when it isn't here or not started yet. */
    private Shelf shelf(String source) {
        var plugin = plugin(source);
        if (plugin == null || !plugin.isEnabled() || broken.contains(source)) return null;
        var shelf = shelves.get(source);
        if (shelf == null) try { shelves.put(source, shelf = MAKERS.get(source).opener.open(plugin.getClass().getClassLoader())); } catch (ReflectiveOperationException | LinkageError problem) { broken(source, problem); }
        return shelf;
    }

    private void broken(String source, Throwable problem) {
        if (broken.add(source)) onimaru.plugin().getLogger().warning("This version of " + MAKERS.get(source).plugin + " works differently than Onimaru expects, so its items can't be shown: " + (problem.getCause() == null ? problem : problem.getCause()));
    }

    private Collection<String> names(String source) {
        var shelf = shelf(source);
        if (shelf == null) return List.of();
        try { return shelf.names().stream().map(String::valueOf).toList(); } catch (ReflectiveOperationException problem) { broken(source, problem); return List.of(); }
    }

    /** Whether the item may still come, because its plugin hasn't loaded its items yet. */
    boolean waiting(Icon icon) {
        var source = icon.source();
        return MAKERS.containsKey(source) && plugin(source) != null && !broken.contains(source) && !loaded.contains(source) && names(source).isEmpty();
    }

    /** One item, not to be changed, or null when it isn't there. */
    ItemStack item(Icon icon) {
        var shelf = MAKERS.containsKey(icon.source()) ? shelf(icon.source()) : null;
        if (shelf == null) return null;
        var known = made.get(icon.id());
        if (known == null) try {
            var item = shelf.make(icon.name());
            if (item != null && !item.isEmpty()) made.put(icon.id(), known = item);
        } catch (ReflectiveOperationException problem) { onimaru.plugin().getLogger().warning(icon.id() + " couldn't be made: " + (problem.getCause() == null ? problem : problem.getCause())); }
        return known;
    }

    /** Why this server doesn't have the item, or null. */
    String problem(Icon icon) {
        var maker = MAKERS.get(icon.source());
        if (maker == null) return "Onimaru doesn't know where " + icon.id() + " comes from. Items from other plugins start with " + Words.or(MAKERS.keySet().stream().map(s -> s + ":").toList()) + ".";
        if (plugin(icon.source()) == null) return icon.id() + " needs the plugin " + maker.plugin + ", which isn't on this server.";
        if (broken.contains(icon.source())) return icon.id() + " can't be shown with this version of " + maker.plugin + ".";
        if (waiting(icon) || item(icon) != null) return null;
        var closest = Words.closest(icon.name(), List.copyOf(names(icon.source())));
        return maker.plugin + " has no item called " + icon.name() + "." + (closest == null ? "" : " Did you mean " + closest + "?");
    }

    /** What a real item is called, or null when it's from none of these plugins. */
    Icon icon(ItemStack item) {
        for (var source : MAKERS.keySet()) {
            var shelf = shelf(source);
            if (shelf == null) continue;
            try { var name = shelf.name(item); if (name != null) return Icon.of(source + ":" + name); }
            catch (ReflectiveOperationException problem) { broken(source, problem); }
            catch (IllegalArgumentException strange) { /* a name Onimaru can't write down, so it stays the item it's made of */ }
        }
        return null;
    }

    /** Makes a button look like the item, without becoming one: nobody can use or sell a button. */
    static void dress(ItemStack button, ItemStack custom, boolean shiny) {
        for (var part : LOOKS.get()) if (custom.hasData(part) && !(shiny && part == DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE)) copy(button, custom, part);
        if (!shiny && !custom.hasData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE) && !custom.getEnchantments().isEmpty()) button.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    private static <T> void copy(ItemStack to, ItemStack from, DataComponentType.Valued<T> part) { to.setData(part, java.util.Objects.requireNonNull(from.getData(part))); }

    /** Every custom item on this server, in alphabetical order. */
    List<Icon> all() {
        var out = new TreeSet<String>();
        for (var source : MAKERS.keySet()) for (var name : names(source)) out.add(source + ":" + name);
        return out.stream().flatMap(id -> { try { return java.util.stream.Stream.of(Icon.of(id)); } catch (IllegalArgumentException strange) { return java.util.stream.Stream.empty(); } }).toList();
    }

    /* ---------- for pictures ---------- */

    /** Writes down how every item looks, so tests can draw it without a server. Only on a server for making plugins, which says where. */
    private void save(String source, Path folder) throws IOException {
        var items = new JsonObject();
        for (var name : names(source)) {
            ItemStack item;
            try { item = item(Icon.of(source + ":" + name)); } catch (IllegalArgumentException strange) { continue; }
            if (item != null) items.add(source + ":" + name, look(item));
        }
        var packs = new JsonArray();
        packs(source).forEach(p -> packs.add(p.toAbsolutePath().normalize().toString()));
        var all = new JsonObject();
        all.add("packs", packs);
        all.add("items", items);
        Files.createDirectories(folder);
        Files.writeString(folder.resolve(source + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(all));
    }

    /** Where the finished resource pack is. The first one that exists is used. */
    private List<Path> packs(String source) {
        Path home = plugin(source).getDataFolder().toPath();
        if (source.equals("nexo")) return List.of(home.resolve("pack/pack.zip"));
        if (source.equals("itemsadder")) return List.of(home.resolve("output/generated.zip"), home.resolve("output_uncompressed"));       // the second is written by "/iazip --uncompressed --apply-to none", when the zip is protected
        var settings = YamlConfiguration.loadConfiguration(new File(home.toFile(), "settings.yml"));
        return java.util.stream.Stream.of(settings.getString("Pack.generation.unprotected-location", ""), settings.getString("Pack.generation.location", ""), home.resolve("pack/pack.zip").toString()).filter(p -> !p.isBlank()).map(Path::of).toList();
    }

    private static JsonObject look(ItemStack item) {
        var out = new JsonObject();
        out.addProperty("item", item.getType().getKey().toString());
        var model = item.getData(DataComponentTypes.ITEM_MODEL);
        if (model != null) out.addProperty("model", model.asString());
        var data = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (data != null) {
            list(out, "floats", data.floats()); list(out, "flags", data.flags()); list(out, "strings", data.strings());
            list(out, "colors", data.colors().stream().map(c -> c.asRGB()).toList());
        }
        var dye = item.getData(DataComponentTypes.DYED_COLOR);
        if (dye != null) out.addProperty("dye", dye.color().asRGB());
        var head = Heads.icon(item);
        if (head != null) out.addProperty("skin", head.name());
        var glint = item.getData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        if (glint != null ? glint : !item.getEnchantments().isEmpty()) out.addProperty("shiny", true);
        list(out, "has", LOOKS.get().stream().filter(item::hasData).map(t -> t.getKey().toString()).sorted().toList());
        return out;
    }

    private static void list(JsonObject to, String name, List<?> values) {
        if (values.isEmpty()) return;
        var array = new JsonArray();
        for (var value : values) switch (value) {
            case Number n -> array.add(n);
            case Boolean b -> array.add(b);
            default -> array.add(value.toString());
        }
        to.add(name, array);
    }
}
