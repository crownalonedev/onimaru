package onimaru.menu;

import onimaru.text.Text;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Exactly what a player sees, as plain data. The server opens it, the picture engine draws it and the checks read it. In the {@code open} slots players can put their own items. */
public record Look(Kind kind, Text title, int rows, Map<Integer, Slot> slots, Set<Integer> open) {
    public enum Kind { MAIN, LIST, CONFIRM, PUT }
    public enum Role { FILLER, BAR, HEADER, ITEM, BACK, CLOSE, PAGE, CANCEL, CONFIRM }

    /** One filled slot. No lines means nothing shows when the player points at it. */
    public record Slot(Icon icon, List<Text> lines, Role role, Set<Click.Kind> clicks) {
        public Slot { lines = List.copyOf(lines); clicks = Set.copyOf(clicks); }
    }

    public Look {
        if (rows < 1 || rows > 6) throw new IllegalArgumentException("A menu has 1 to 6 rows, not " + rows + ".");
        for (int slot : slots.keySet()) if (slot < 0 || slot >= rows * 9) throw new IllegalArgumentException("Slot " + slot + " is outside a menu with " + rows + " rows.");
        slots = Collections.unmodifiableMap(new TreeMap<>(slots));
        open = Collections.unmodifiableSet(new TreeSet<>(open));
        for (int slot : open) if (slots.containsKey(slot) || slot < 0 || slot >= rows * 9) throw new IllegalArgumentException("Slot " + slot + " can't be open for items.");
    }

    public Look(Kind kind, Text title, int rows, Map<Integer, Slot> slots) { this(kind, title, rows, slots, Set.of()); }
}
