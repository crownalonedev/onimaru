package onimaru.render;

import onimaru.menu.Icon;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Items from packs, in each way Nexo, ItemsAdder and Oraxen write them. */
class PackTest {
    private static final int RED = 0xFFFF0000, GREEN = 0xFF00FF00, BLUE = 0xFF0000FF;
    @TempDir Path folder;
    GameFiles files;

    @BeforeEach void open() { files = GameFiles.installed("1.21.11"); }
    @AfterEach void close() throws Exception { files.close(); }

    static byte[] picture(int color) throws Exception {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) image.setRGB(i % 16, i / 16, color);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    static String flat(String name) { return "{\"parent\":\"item/generated\",\"textures\":{\"layer0\":\"gems:" + name + "\"}}"; }
    static String use(String name) { return "{\"type\":\"model\",\"model\":\"gems:" + name + "\"}"; }

    /** A pack with a red, a green and a blue picture, and these files. */
    Path pack(String about, Map<String, String> more) throws Exception {
        var path = folder.resolve("pack.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(path))) {
            put(zip, "pack.mcmeta", about.getBytes(StandardCharsets.UTF_8));
            for (var c : Map.of("red", RED, "green", GREEN, "blue", BLUE).entrySet()) {
                put(zip, "assets/gems/textures/" + c.getKey() + ".png", picture(c.getValue()));
                put(zip, "assets/gems/models/" + c.getKey() + ".json", flat(c.getKey()).getBytes(StandardCharsets.UTF_8));
            }
            for (var f : more.entrySet()) put(zip, f.getKey(), f.getValue().getBytes(StandardCharsets.UTF_8));
        }
        return path;
    }
    static void put(ZipOutputStream zip, String name, byte[] data) throws Exception { zip.putNextEntry(new ZipEntry(name)); zip.write(data); zip.closeEntry(); }

    /** What a test server saves. */
    ItemPainter saved(String source, String items, Path... packs) throws Exception {
        var where = String.join(",", java.util.Arrays.stream(packs).map(p -> "\"" + p.toString().replace("\\", "/") + "\"").toList());
        Files.createDirectories(folder.resolve("textures"));
        Files.writeString(folder.resolve("textures/" + source + ".json"), "{\"packs\":[" + where + "],\"items\":{" + items + "}}");
        return new ItemPainter(files.textures(folder.resolve("textures")));
    }
    static int middle(ItemPainter painter, String id) { return painter.draw(Icon.of(id), 1).image().getRGB(8, 8); }
    static final String ABOUT = "{\"pack\":{\"description\":\"\",\"pack_format\":75}}";

    @Test void itemsWithTheirOwnModel() throws Exception {
        var painter = saved("nexo", "\"nexo:ruby\":{\"item\":\"minecraft:paper\",\"model\":\"gems:ruby\"}", pack(ABOUT, Map.of("assets/gems/items/ruby.json", "{\"model\":" + use("red") + "}")));
        assertEquals(Pixels.lit(RED), middle(painter, "nexo:ruby"));
        assertEquals(List.of(), painter.draw(Icon.of("nexo:ruby"), 1).notes());
        assertNotEquals(Pixels.lit(RED), middle(painter, "paper"));
    }

    @Test void itemsWithANumber() throws Exception {
        var paper = "{\"model\":{\"type\":\"range_dispatch\",\"property\":\"custom_model_data\",\"entries\":[{\"threshold\":1001,\"model\":" + use("green") + "},{\"threshold\":1000,\"model\":" + use("red") + "}],\"fallback\":" + use("blue") + "}}";
        var painter = saved("itemsadder", "\"itemsadder:gems:ruby\":{\"item\":\"minecraft:paper\",\"model\":\"minecraft:paper\",\"floats\":[1000.0]},\"itemsadder:gems:jade\":{\"item\":\"minecraft:paper\",\"floats\":[1001.0]}", pack(ABOUT, Map.of("assets/minecraft/items/paper.json", paper)));
        assertEquals(Pixels.lit(RED), middle(painter, "itemsadder:gems:ruby"));
        assertEquals(Pixels.lit(GREEN), middle(painter, "itemsadder:gems:jade"));
        assertEquals(Pixels.lit(BLUE), middle(painter, "paper"), "the pack changes normal paper too");
    }

    @Test void itemsWithAName() throws Exception {
        var paper = "{\"model\":{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":0,\"cases\":[{\"when\":\"oraxen:jade\",\"model\":" + use("green") + "},{\"when\":[\"oraxen:ruby\"],\"model\":" + use("red") + "}],\"fallback\":" + use("blue") + "}}";
        var painter = saved("oraxen", "\"oraxen:ruby\":{\"item\":\"minecraft:paper\",\"model\":\"minecraft:paper\",\"strings\":[\"oraxen:ruby\"]}", pack(ABOUT, Map.of("assets/minecraft/items/paper.json", paper)));
        assertEquals(Pixels.lit(RED), middle(painter, "oraxen:ruby"));
    }

    @Test void filesForThisVersionComeFirst() throws Exception {
        var about = "{\"pack\":{\"description\":\"\",\"min_format\":[55,0],\"max_format\":99},\"overlays\":{\"entries\":[{\"directory\":\"new\",\"min_format\":[75,0],\"max_format\":[75,2]},{\"directory\":\"newer\",\"min_format\":80,\"max_format\":99},{\"directory\":\"old\",\"formats\":[46,60]},{\"directory\":\"older\",\"formats\":{\"min_inclusive\":34,\"max_inclusive\":45}}]}}";
        String at = "assets/gems/items/ruby.json", blue = "{\"model\":" + use("blue") + "}";
        var painter = saved("nexo", "\"nexo:ruby\":{\"item\":\"minecraft:paper\",\"model\":\"gems:ruby\"}", pack(about, Map.of(at, blue, "old/" + at, blue, "older/" + at, blue, "newer/" + at, blue, "new/" + at, "{\"model\":" + use("red") + "}")));
        assertEquals(Pixels.lit(RED), middle(painter, "nexo:ruby"));
    }

    @Test void problemsAreExplained() throws Exception {
        String ruby = "\"nexo:ruby\":{\"item\":\"minecraft:paper\",\"model\":\"gems:ruby\"}";
        var missing = folder.resolve("nothing.zip");
        assertEquals(List.of("nexo:ruby can't be drawn: its resource pack isn't at " + missing), saved("nexo", ruby, missing).draw(Icon.of("nexo:ruby"), 1).notes());
        var broken = Files.writeString(folder.resolve("protected.zip"), "not a zip");
        assertTrue(saved("nexo", ruby, broken).draw(Icon.of("nexo:ruby"), 1).notes().getFirst().endsWith("can't be read. Turn off its protection against unzipping on the test server"));
        var painter = saved("nexo", ruby, broken, pack(ABOUT, Map.of()));
        assertEquals(List.of("nexo:ruby can't be drawn: the resource pack has no item called gems:ruby"), painter.draw(Icon.of("nexo:ruby"), 1).notes(), "the second place is tried too");
        assertEquals("There was no nexo:rubi on the test server. Did you mean nexo:ruby? If it's new, start the test server again", painter.draw(Icon.of("nexo:rubi"), 1).mistake());
    }

    @Test void invisibleItemsAndBadFiles() throws Exception {
        var painter = saved("nexo", "\"nexo:gap\":{\"item\":\"minecraft:paper\",\"model\":\"gems:gap\"},\"nexo:bad\":{\"item\":\"minecraft:paper\",\"model\":\"gems:bad\"},\"nexo:fake\":{\"item\":\"minecraft:paper\",\"model\":\"gems:fake\"}",
            pack(ABOUT, Map.of("assets/gems/items/gap.json", "{\"model\":{\"type\":\"empty\"}}", "assets/gems/items/bad.json", "{oops", "assets/gems/items/fake.json", "{\"model\":" + use("fake") + "}", "assets/gems/models/fake.json", flat("fake"), "assets/gems/textures/fake.png", "not a picture")));
        assertEquals(0, middle(painter, "nexo:gap"));
        assertEquals(List.of("nexo:gap is invisible on purpose, so its slot looks empty"), painter.draw(Icon.of("nexo:gap"), 1).notes());
        assertFalse(painter.draw(Icon.of("nexo:bad"), 1).notes().isEmpty());
        assertEquals(List.of("fake: the picture gems:fake is missing"), painter.draw(Icon.of("nexo:fake"), 1).notes());
    }
}
