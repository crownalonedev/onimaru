package onimaru.menu;

import java.util.Objects;

/** Some of one item, such as 32 diamonds or a worn sword. Changing it gives a copy, and giving that to a player gives them the changed item with everything else it had. */
public final class Thing {
    private final Icon icon;
    private final int amount;
    private final boolean plain;
    private final String name;
    private final double wear;
    private final Object item;
    private final boolean recounted, renamed, reworn;

    private Thing(Icon icon, int amount, boolean plain, String name, double wear, Object item, boolean recounted, boolean renamed, boolean reworn) {
        if (amount < 1) throw new IllegalArgumentException("There must be at least 1 of an item, not " + amount + ".");
        if (!(wear >= 0 && wear <= 1)) throw new IllegalArgumentException("Wear goes from 0 to 1, not " + wear + ".");
        this.icon = icon; this.amount = amount; this.plain = plain; this.name = name; this.wear = wear; this.item = item;
        this.recounted = recounted; this.renamed = renamed; this.reworn = reworn;
    }

    /** Normal items, to give to someone or to use in a test. */
    public static Thing of(Icon icon, int amount) { return new Thing(icon, amount, true, icon.title(), 0, null, false, false, false); }
    public static Thing of(String icon, int amount) { return of(Icon.of(icon), amount); }
    /** For the server: what one of its items is. */
    public static Thing real(Icon icon, int amount, boolean plain, String name, double wear, Object item) { return new Thing(icon, amount, plain, name, wear, item, false, false, false); }

    public Icon icon() { return icon; }
    public int amount() { return amount; }
    /** False when it has its own name, enchantments, damage or anything else that makes it more than the normal item. */
    public boolean plain() { return plain; }
    /** Its own name, or the normal one. */
    public String name() { return name; }
    /** How worn a tool or armor piece is, from 0 for new to 1 for about to break. Always 0 for things that don't wear out. */
    public double wear() { return wear; }

    /** The same item, this many of it. */
    public Thing count(int amount) { return new Thing(icon, amount, plain, name, wear, item, true, renamed, reworn); }
    /** The same item with its own name. */
    public Thing named(String name) { return new Thing(icon, amount, false, name, wear, item, recounted, true, reworn); }
    /** The same item, this worn. 0 repairs it. */
    public Thing worn(double wear) { return new Thing(icon, amount, wear == 0 && (item == null ? name.equals(icon.title()) : plain), name, wear, item, recounted, renamed, true); }

    /** Whether {@link #count}, {@link #named} or {@link #worn} was used, so the server knows what to change on the real item. */
    public boolean recounted() { return recounted; }
    public boolean renamed() { return renamed; }
    public boolean reworn() { return reworn; }

    /** The server's own item, or null for one made in code. */
    public Object item() { return item; }

    /** The server's own item, such as {@code as(ItemStack.class)}. */
    public <T> T as(Class<T> type) {
        if (!type.isInstance(item)) throw new IllegalStateException(name + " was made in code and isn't a " + type.getSimpleName() + ". Only items from a real server are.");
        return type.cast(item);
    }

    @Override public boolean equals(Object other) { return other instanceof Thing t && icon.equals(t.icon) && amount == t.amount && plain == t.plain && name.equals(t.name) && wear == t.wear && Objects.equals(item, t.item); }
    @Override public int hashCode() { return Objects.hash(icon, amount, name); }
    @Override public String toString() { return amount + "x " + name + (wear > 0 ? " (" + Math.round(wear * 100) + "% worn)" : ""); }
}
