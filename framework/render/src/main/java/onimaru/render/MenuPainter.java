package onimaru.render;

import onimaru.menu.Icon;
import onimaru.menu.Look;
import onimaru.menu.Thing;
import onimaru.text.Color;
import onimaru.text.Job;
import onimaru.text.Text;
import onimaru.text.Theme;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Draws a menu as the player sees it, optionally with the description of the slot they point at. */
public final class MenuPainter {
    /** Versions whose menus were compared with real screenshots: the frame, titles, icons, amounts and descriptions. */
    private static final Set<String> CHECKED = Set.of("1.21.11");
    private static final int EDGE = 12, WIDTH = 176;

    private final GameFiles files;
    private final GameFont font;
    private final ItemPainter items;
    private final Theme theme;

    public MenuPainter(GameFiles files, Theme theme) { this.files = files; this.theme = theme; font = new GameFont(files); items = new ItemPainter(files); }

    public Picture paint(Look look, Integer pointedAt, int scale) { return paint(look, pointedAt, Map.of(), scale); }

    /** {@code put} is what the player has put in the open slots. */
    public Picture paint(Look look, Integer pointedAt, Map<Integer, Thing> put, int scale) {
        var mistakes = new LinkedHashSet<String>();
        var notes = new LinkedHashSet<String>();
        var tip = pointedAt == null || !look.slots().containsKey(pointedAt) ? List.<Text>of() : look.slots().get(pointedAt).lines();
        int height = look.rows() * 18 + 114, x = EDGE, y = EDGE, wide = WIDTH + EDGE * 2, high = height - 1 + EDGE * 2, tipX = 0, tipY = 0, tipW = 0, tipH = 0;
        if (!tip.isEmpty()) {
            tipW = tip.stream().mapToInt(font::width).max().orElse(0);
            tipH = tip.size() == 1 ? 8 : tip.size() * 10;
            tipX = x + 8 + pointedAt % 9 * 18 + 8 + 12;
            tipY = Math.max(y + 4, y + 18 + pointedAt / 9 * 18 + 8 - 12);
            wide = Math.max(wide, tipX + tipW + EDGE);
            high = Math.max(high, tipY + tipH + EDGE);
        }
        var sheet = new Sheet(files, font, theme, wide, high, scale, notes);
        var chest = files.texture("minecraft:gui/container/generic_54").orElseThrow();
        sheet.copy(chest, 0, 0, WIDTH, look.rows() * 18 + 17, x, y);
        sheet.copy(chest, 0, 126, WIDTH, 96, x, y + look.rows() * 18 + 17);
        sheet.text(look.title(), x + 8, y + 6, false);
        sheet.text(Text.of(Job.TITLE, "Inventory"), x + 8, y + height - 94, false);
        var icons = new TreeMap<Integer, Icon>();
        put.forEach((slot, thing) -> icons.put(slot, thing.icon().count(thing.amount())));
        look.slots().forEach((slot, what) -> icons.put(slot, what.icon()));
        icons.forEach((slot, icon) -> {
            int sx = x + 8 + slot % 9 * 18, sy = y + 18 + slot / 9 * 18;
            boolean on = slot.equals(pointedAt);
            if (on) sheet.sprite("container/slot_highlight_back", sx - 4, sy - 4);
            var item = items.draw(icon, scale);
            sheet.stamp(item.image(), sx * scale, sy * scale);
            if (item.mistake() != null) mistakes.add(item.mistake());
            notes.addAll(item.notes());
            if (icon.count() > 1) {
                var count = Text.custom(String.valueOf(icon.count()), new Color(0xFFFFFF));
                sheet.text(count, sx + 17 - font.width(count), sy + 9, true);
            }
            if (put.containsKey(slot) && put.get(slot).wear() > 0) {
                double left = 1 - put.get(slot).wear();
                sheet.fill(sx + 2, sy + 13, 13, 2, 0xFF000000);
                sheet.fill(sx + 2, sy + 13, (int) Math.round(13 * left), 1, java.awt.Color.HSBtoRGB((float) left / 3, 1, 1));
            }
            if (on) sheet.sprite("container/slot_highlight_front", sx - 4, sy - 4);
        });
        if (!tip.isEmpty()) {
            sheet.description(tip, tipX, tipY);
        }
        if (!CHECKED.contains(files.version())) notes.add("Pictures for Minecraft " + files.version() + " are not verified against the real game yet");
        else if (put.values().stream().anyMatch(t -> t.wear() > 0)) notes.add("The bar of worn items is not verified against the real game yet");
        return new Picture(sheet.image, List.copyOf(mistakes), List.copyOf(notes));
    }
}
