package onimaru.render;

import onimaru.menu.*;
import onimaru.text.*;
import org.junit.jupiter.api.*;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PainterTest {
    static GameFiles files;
    @BeforeAll static void open() { files = GameFiles.installed("1.21.11"); }
    @AfterAll static void close() throws Exception { files.close(); }

    static Picture picture(Button button) { return new MenuPainter(files, Theme.standard()).paint(Menu.main("Shop").item(button).build().look(0), 22, 1); }
    static List<String> notes(Button button) { return picture(button).notes(); }

    @Test void lettersAreAsWideAsInTheGame() {
        var font = new GameFont(files);
        assertEquals(6 + 2 + 2 + 6, font.width(Text.of(Job.LABEL, "Hi!a")));
        assertEquals(4, font.width(Text.of(Job.LABEL, " ")));
        assertEquals(font.width(Text.of(Job.VALUE, "Shop")) + 4, font.width(Text.bold(Job.VALUE, "Shop")));
    }

    @Test void unknownThingsAreReported() {
        assertEquals(List.of("Minecraft 1.21.11 has no item called dimond"), picture(Button.of("dimond").name("Oops", Shade.AQUA)).mistakes());
        assertTrue(notes(Button.of("nexo:ruby").name("Ruby", Shade.AQUA)).contains("nexo:ruby can't be drawn until the test server has run once with the plugin that has it (./gradlew runServer), so its look gets saved"));
        assertTrue(notes(Button.of("stone").name("石", Shade.AQUA)).stream().anyMatch(n -> n.contains("石")));
    }

    /** Expected values were read straight from the game's files with a different program. */
    @Test void grayPicturesKeepTheirExactShade() { assertEquals("66191919", Integer.toHexString(files.texture("minecraft:block/black_stained_glass").orElseThrow().getRGB(5, 5))); }

    /** Read from a screenshot of the real 1.21.11: the game's full light is a little less than white, on items and on letters. */
    @Test void theLightIsTheGames() {
        assertEquals("ffe00000", Integer.toHexString(new ItemPainter(files).draw(Icon.of("barrier"), 1).image().getRGB(8, 2)), "the red of the Close button");
        var look = Menu.main("Shop").build().look(0);
        var image = new MenuPainter(files, Theme.standard()).paint(look, null, 1).image();
        var colors = new java.util.HashSet<Integer>();
        for (int y = 0; y < 30; y++) for (int x = 0; x < image.getWidth(); x++) colors.add(image.getRGB(x, y) & 0xFFFFFF);
        assertTrue(colors.contains(0x1F3E9E), "the blue of a menu's title");
        assertFalse(colors.contains(0x1F3FA0));
    }

    /** Menus were compared with real screenshots of 1.21.11: the frame, titles, icons, amounts and descriptions. Worn items weren't. */
    @Test void onlyWhatWasComparedLosesTheLabel() {
        assertEquals(List.of(), notes(Button.of(Icon.of("diamond").count(16)).name("Diamond", onimaru.text.Shade.AQUA)));
        var look = Menu.put("Repair", onimaru.text.Shade.CYAN).slots(1).cancel("Back.", Click::close).blocked("No", d -> { }).build().look(0);
        var painter = new MenuPainter(files, Theme.standard());
        int slot = look.open().iterator().next();
        assertEquals(List.of(), painter.paint(look, null, java.util.Map.of(slot, Thing.of("diamond_sword", 1)), 1).notes());
        assertEquals(List.of("The bar of worn items is not verified against the real game yet"), painter.paint(look, null, java.util.Map.of(slot, Thing.of("diamond_sword", 1).worn(.5)), 1).notes());
    }

    @Test void aMissingVersionIsExplained() {
        var problem = assertThrows(IllegalStateException.class, () -> GameFiles.installed("0.0.1"));
        assertTrue(problem.getMessage().startsWith("Minecraft 0.0.1 isn't installed here."));
    }

    @Test void everyItemInTheGameIsDrawnOrReported() {
        var painter = new ItemPainter(files);
        var why = new TreeMap<String, List<String>>();
        var all = files.items();
        for (var id : all) for (var note : painter.draw(Icon.of(id), 2).notes()) why.computeIfAbsent(note.replace(id.substring(10), "*"), k -> new ArrayList<>()).add(id.substring(10));
        System.out.println(all.size() + " items");
        why.forEach((note, ids) -> System.out.println(ids.size() + "  " + note + "  " + ids.subList(0, Math.min(8, ids.size()))));
        assertTrue(painter.unsupported().size() < 130);
    }

    @Test void drawASampleOfTrickyItems() {
        var ids = List.of("oak_stairs", "oak_fence", "anvil", "hopper", "cactus", "lever", "torch", "oak_door", "glass", "leather_chestplate", "potion", "grass_block", "oak_leaves", "stone_slab", "enchanting_table", "lectern", "piston", "observer", "brewing_stand", "cauldron", "cake", "dragon_egg", "slime_block", "honey_block", "azalea", "big_dripleaf", "spyglass", "compass", "clock", "crossbow", "oak_trapdoor", "stone_button", "scaffolding", "bell", "campfire", "candle", "lantern",
            "chest", "ender_chest", "copper_chest", "red_bed", "white_banner", "red_banner", "shield", "shulker_box", "pink_shulker_box", "conduit", "decorated_pot", "trident", "player_head", "zombie_head", "creeper_head", "skeleton_skull", "wither_skeleton_skull", "piglin_head", "dragon_head", "copper_golem_statue");
        var menu = Menu.list(Category.of("Tricky", Shade.AQUA, Icon.of("anvil"), "Hard to draw."), "Test").back(v -> null).items(ids, id -> Button.of(id).name(id, Shade.AQUA)).build();
        for (int page = 0; page < menu.pages(); page++) new MenuPainter(files, Theme.standard()).paint(menu.look(page), null, 4).save(Path.of("build/pictures/tricky-" + (page + 1) + ".png"));
    }
}
