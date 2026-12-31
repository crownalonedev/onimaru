package onimaru.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.menu.Icon;
import onimaru.menu.Look;
import onimaru.menu.Thing;
import onimaru.text.Job;
import onimaru.text.Text;
import onimaru.text.Touch;
import onimaru.text.Words;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** Turns looks into real items and text. */
final class Items {
    private final Onimaru onimaru;
    private final Set<String> reported = new HashSet<>();
    /** {@code skin} is what someone wears now, for their head. */
    private record Key(Icon icon, List<Text> lines, String skin) { }
    /** Making an item is the slowest part of a menu, and most of them are the same glass and buttons again and again. */
    private final Map<Key, ItemStack> made = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, ItemStack> eldest) { return size() > 1_000; }
    };
    private int builds;

    Items(Onimaru onimaru) { this.onimaru = onimaru; }

    /** The item for a slot. The server copies it into the inventory, so one can be used in many places. */
    ItemStack item(Look.Slot slot) { return made.computeIfAbsent(new Key(slot.icon(), slot.lines(), Heads.worn(slot.icon())), k -> build(slot)); }

    /** After the colors or the items of another plugin changed. */
    void forget() { made.clear(); reported.clear(); }

    /** How many items were really made, for tests. */
    int builds() { return builds; }

    private ItemStack build(Look.Slot slot) {
        builds++;
        var icon = slot.icon();
        var custom = custom(icon);
        var item = ItemStack.of(custom == null ? material(icon) : custom.getType());
        item.editMeta(meta -> {
            if (slot.lines().isEmpty()) meta.setHideTooltip(true);
            else {
                meta.displayName(text(slot.lines().getFirst()));
                meta.lore(slot.lines().subList(1, slot.lines().size()).stream().map(this::text).toList());
            }
            meta.addItemFlags(ItemFlag.values());                       // no "+7 Attack Damage" under a button
            if (icon.glint()) meta.setEnchantmentGlintOverride(true);
            if (icon.count() > item.getMaxStackSize()) meta.setMaxStackSize(icon.count());
        });
        if (custom != null) Packs.dress(item, custom, icon.glint());
        item.setAmount(icon.count());
        return item;
    }

    Component text(Text text) {
        var line = Component.text();
        for (var part : text.parts()) {
            var words = Component.text(part.words(), TextColor.color(onimaru.theme().color(part).rgb())).decoration(TextDecoration.BOLD, part.bold()).decoration(TextDecoration.ITALIC, false);
            if (part.struck()) words = words.decorate(TextDecoration.STRIKETHROUGH);
            if (part.touch() != null) {
                if (!part.touch().hover().isEmpty()) words = words.hoverEvent(HoverEvent.showText(lines(part.touch().hover())));
                if (part.touch().click() != null) words = words.clickEvent(click(part.touch().click()));
            }
            line.append(words);
        }
        return line.build();
    }

    /** A chat message behind the tag, with its other lines under it. */
    Component block(Text message, List<Text> under) {
        var first = text(onimaru.tag() == null ? message : onimaru.tag().plus(message));
        return under.isEmpty() ? first : first.appendNewline().append(lines(under.stream().map(l -> Text.of(Job.LABEL, "  ").plus(l)).toList()));
    }

    Component lines(List<Text> lines) { return Component.join(JoinConfiguration.newlines(), lines.stream().map(this::text).toList()); }

    private ClickEvent click(Touch.Click click) {
        return switch (click) {
            case Touch.Suggest s -> ClickEvent.suggestCommand(s.words());
            case Touch.Copy c -> ClickEvent.copyToClipboard(c.words());
            case Touch.Open o -> ClickEvent.openUrl(o.address());
            case Touch.Run r -> {
                var used = new HashSet<UUID>();             // the same message can go to many players, and each may click once
                yield ClickEvent.callback(who -> {
                    if (!(who instanceof Player player) || !onimaru.plugin().isEnabled() || !used.add(player.getUniqueId())) return;
                    try { r.run().accept(onimaru.viewer(player)); } catch (RuntimeException problem) {
                        onimaru.plugin().getLogger().log(Level.SEVERE, "A chat button failed for " + player.getName(), problem);
                        onimaru.viewer(player).deny(Text.of(Job.DANGER, "Something went wrong. Please tell the server staff."));
                    }
                }, ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).lifetime(Duration.ofMinutes(5)).build());
            }
        };
    }

    /** A head, or the item from another plugin. Null for a normal item, and when it isn't there or hasn't loaded yet. */
    private ItemStack custom(Icon icon) { return icon.isHead() ? Heads.item(icon) : icon.source().equals("minecraft") ? null : onimaru.packs().item(icon); }

    private Material material(Icon icon) {
        if (onimaru.packs().waiting(icon)) return Material.PAPER;       // drawn again once its plugin has loaded it
        var problem = problem(icon);
        if (problem == null) return Material.matchMaterial(icon.id());
        if (reported.add(icon.id())) onimaru.plugin().getLogger().warning(problem + " Showing paper instead.");
        return Material.PAPER;
    }

    /** Why this server doesn't have the item, or null. */
    String problem(Icon icon) {
        if (icon.isHead()) return null;
        if (!icon.source().equals("minecraft")) return onimaru.packs().problem(icon);
        if (item(Material.matchMaterial(icon.id()))) return null;
        var closest = Words.closest(icon.name(), Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && item(m)).map(m -> m.getKey().getKey()).toList());
        return "Minecraft has no item called " + icon.name() + "." + (closest == null ? "" : " Did you mean " + closest + "?");
    }

    /** What a real item is, for the plugin. */
    Thing thing(ItemStack item) {
        var custom = onimaru.packs().icon(item);
        if (custom == null) custom = Heads.icon(item);
        var icon = custom != null ? custom : Icon.of(item.getType().getKey().toString());
        var normal = custom == null ? ItemStack.of(item.getType()) : custom(custom);
        var name = name(item);
        if (name == null) name = icon.title();
        return Thing.real(icon, item.getAmount(), item.isSimilar(normal), name, Math.clamp(lasts(item) == 0 || !(item.getItemMeta() instanceof Damageable d) ? 0.0 : (double) d.getDamage() / lasts(item), 0, 1), item);
    }

    /** The real item, or a normal one for something made in code. */
    ItemStack stack(Thing thing) {
        ItemStack out;
        if (thing.item() instanceof ItemStack item) out = thing.recounted() ? item.asQuantity(thing.amount()) : item.clone();
        else {
            var problem = problem(thing.icon());
            if (problem != null) throw new IllegalArgumentException(problem);
            var custom = custom(thing.icon());
            if (custom == null && !thing.icon().source().equals("minecraft")) throw new IllegalArgumentException(thing.icon().id() + " hasn't been loaded yet.");
            out = custom != null ? custom.asQuantity(thing.amount()) : ItemStack.of(Material.matchMaterial(thing.icon().id()), thing.amount());
        }
        // The name can be something a player typed, so it stays plain words.
        if (thing.renamed()) out.editMeta(m -> m.displayName(Component.text(thing.name()).decoration(TextDecoration.ITALIC, false)));
        if (thing.reworn() && lasts(out) > 0) out.editMeta(Damageable.class, m -> m.setDamage((int) Math.round(thing.wear() * lasts(out))));
        return out;
    }

    /** Its own name, or null. Items from other plugins often have one that isn't a rename. */
    private static String name(ItemStack item) {
        if (!item.hasItemMeta()) return null;
        var meta = item.getItemMeta();
        var name = meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
        return name == null ? null : PlainTextComponentSerializer.plainText().serialize(name);
    }

    /** How much damage it can take, or 0 when it doesn't wear out. */
    private static int lasts(ItemStack item) { return item.getItemMeta() instanceof Damageable d && d.hasMaxDamage() ? d.getMaxDamage() : item.getType().getMaxDurability(); }

    private static boolean item(Material material) { return material != null && material.isItem() && !material.isAir(); }
}
