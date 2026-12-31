package onimaru.render;

import com.sun.net.httpserver.HttpServer;
import onimaru.menu.Icon;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Chests, beds, banners, shields, heads and the other items whose shape isn't in the game's files. */
class SpecialItemsTest {
    private static final String SKIN = "ab".repeat(32);
    private static final int RED = 0xFFFF0000, GREEN = 0xFF00FF00;
    @TempDir Path folder;
    GameFiles files;
    HttpServer web;
    final Map<String, byte[]> skins = new ConcurrentHashMap<>();
    final AtomicInteger asked = new AtomicInteger();

    @BeforeEach void open() throws Exception {
        web = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        web.createContext("/texture/", e -> {
            asked.incrementAndGet();
            var skin = skins.get(e.getRequestURI().getPath().substring(9));
            e.sendResponseHeaders(skin == null ? 404 : 200, skin == null ? -1 : skin.length);
            if (skin != null) e.getResponseBody().write(skin);
            e.close();
        });
        web.start();
        files = files();
    }
    @AfterEach void close() throws Exception { files.close(); web.stop(0); }
    GameFiles files() { return GameFiles.installed("1.21.11").skins(folder.resolve("skins"), URI.create("http://127.0.0.1:" + web.getAddress().getPort() + "/texture/")); }

    /** Read from the running game on 2026-12-30: how many sides each has, its lowest and highest corner, and a sum that changes when a picture is on the wrong corner. */
    @ParameterizedTest @CsvSource({
        "chest, 18, 1.00, 0.00, 1.00, 15.00, 14.00, 16.00, 560.00",
        "red_bed, 36, 0.00, 0.00, -16.00, 16.00, 9.00, 16.00, 864.12",
        "red_banner, 24, 1.33, 0.00, 7.33, 14.67, 29.34, 9.54, 1202.92",
        "pink_shulker_box, 12, 0.00, 0.00, 0.00, 16.00, 16.00, 16.00, 518.02",
        "shield, 12, -6.00, -11.00, -5.00, 6.00, 11.00, 2.00, -44.12",
        "conduit, 6, 5.00, 5.00, 5.00, 11.00, 11.00, 11.00, 248.25",
        "decorated_pot, 20, 1.00, 0.00, 1.00, 15.00, 19.90, 15.00, 919.83",
        "trident, 30, -2.50, -27.00, -0.50, 2.50, 4.00, 0.50, -238.75",
        "skeleton_skull, 6, 4.00, 0.00, 4.00, 12.00, 8.00, 12.00, 118.00",
        "wither_skeleton_skull, 6, 4.00, 0.00, 4.00, 12.00, 8.00, 12.00, 118.00",
        "zombie_head, 12, 3.75, -0.25, 3.75, 12.25, 8.25, 12.25, 407.88",
        "creeper_head, 6, 4.00, 0.00, 4.00, 12.00, 8.00, 12.00, 118.00",
        "piglin_head, 36, -0.49, 0.00, 4.00, 16.49, 8.00, 13.00, 1127.43",
        "dragon_head, 42, 2.00, -2.33, 3.50, 14.00, 14.99, 26.00, 2092.88",
        "player_head, 12, 3.75, -0.25, 3.75, 12.25, 8.25, 12.25, 407.88",
        "copper_golem_statue, 54, 1.00, 0.01, 2.98, 15.00, 24.00, 14.00, 2940.11"})
    void everyShapeIsTheGames(String item, int sides, double x, double y, double z, double toX, double toY, double toZ, double pictures) {
        var notes = new ArrayList<String>();
        var faces = new ItemPainter(files).faces(Icon.of(item), notes);
        assertEquals(List.of(), notes);
        assertEquals(sides, faces.size());
        double[] all = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9, 0};
        for (var face : faces) for (int i = 0; i < 4; i++) {
            var p = face.corners()[i];
            var uv = face.uv()[i];
            for (int k = 0; k < 3; k++) { all[k] = Math.min(all[k], p[k]); all[3 + k] = Math.max(all[3 + k], p[k]); }
            all[6] += p[0] * uv[0] + p[1] * uv[1] + p[2] * uv[0];
        }
        assertArrayEquals(new double[]{x, y, z, toX, toY, toZ, pictures}, all, .011);
    }

    @Test void nothingInTheGameIsLeftOut() {
        var painter = new ItemPainter(files);
        var left = new TreeSet<String>();
        for (var id : files.items()) { var drawn = painter.draw(Icon.of(id), 1); if (drawn.mistake() != null || drawn.notes().stream().anyMatch(n -> n.contains("special shape") || n.contains("missing"))) left.add(id); }
        assertEquals(List.of(), List.copyOf(left));
    }

    @Test void aBannerHasItsColor() {
        assertEquals(0xB02E26, new ItemPainter(files).faces(Icon.of("red_banner"), new ArrayList<>()).getLast().tint());
        assertNotEquals(middle(Icon.of("red_banner")), middle(Icon.of("blue_banner")));
    }

    /* ---------- skins ---------- */

    /** A face in one color, and a hat in another or none. */
    static byte[] skin(int height, int face, int hat) throws Exception {
        var image = new BufferedImage(64, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < Math.min(32, height); y++) for (int x = 0; x < 64; x++) image.setRGB(x, y, x < 32 ? face : hat);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
    ItemPainter.Drawn draw(Icon icon) { return new ItemPainter(files).draw(icon, 1); }
    int middle(Icon icon) { return draw(icon).image().getRGB(8, 8); }
    static boolean red(int rgb) { return (rgb >> 16 & 255) > 60 && (rgb & 0xFFFF) == 0; }
    static boolean green(int rgb) { return (rgb >> 8 & 255) > 60 && (rgb & 0xFF00FF) == 0; }

    @Test void aSkinIsDownloadedOnce() throws Exception {
        skins.put(SKIN, skin(64, RED, 0));
        assertTrue(red(middle(Icon.head(SKIN))));
        assertEquals(List.of(), draw(Icon.head(SKIN)).notes());
        files.close();
        files = files();
        assertTrue(red(middle(Icon.head(SKIN))));
        assertEquals(1, asked.get(), "the second time it comes from the folder");
    }

    @Test void theHatGoesOverTheFace() throws Exception {
        skins.put(SKIN, skin(64, RED, GREEN));
        assertTrue(green(middle(Icon.head(SKIN))));
    }

    /** As the game does: those have no see-through parts of their own. */
    @Test void oldSkinsWithAFullHatHaveNone() throws Exception {
        skins.put(SKIN, skin(32, RED, GREEN));
        assertTrue(red(middle(Icon.head(SKIN))));
    }

    @Test void aFaceIsNeverSeeThrough() throws Exception {
        skins.put(SKIN, skin(64, 0x00FF0000, 0));
        assertTrue(red(middle(Icon.head(SKIN))));
    }

    @Test void aSkinThatDoesntExistIsAMistake() {
        var drawn = draw(Icon.head(SKIN));
        assertEquals("There is no skin " + SKIN + " on Minecraft's skin server", drawn.mistake());
        assertFalse(Files.exists(folder.resolve("skins/" + SKIN + ".png")));
    }

    @Test void somethingElseThanASkinIsAMistake() {
        skins.put(SKIN, "hello".getBytes());
        assertNotNull(draw(Icon.head(SKIN)).mistake());
        assertFalse(Files.exists(folder.resolve("skins/" + SKIN + ".png")));
    }

    /** The ids can come from a file the test server saved, so they are never trusted as a place or an address. */
    @Test void anythingElseThanAnIdIsNeverLookedUp() throws Exception {
        Files.createDirectories(folder.resolve("skins"));
        Files.write(folder.resolve("outside.png"), skin(64, RED, 0));
        for (var id : List.of("../outside", "http://localhost:" + web.getAddress().getPort() + "/" + SKIN, SKIN + "/../x", "")) {
            var skin = files.skins().of(id);
            assertNull(skin.image(), id);
            assertEquals("\"" + id + "\" isn't the id of a skin", skin.mistake());
        }
        assertEquals(0, asked.get());
    }

    @Test void withoutInternetTheRestIsStillDrawn() {
        web.stop(0);
        var drawn = draw(Icon.head(SKIN));
        assertNull(drawn.mistake());
        assertEquals(List.of("The skin " + SKIN + " couldn't be downloaded, so this head isn't drawn. Try again with internet"), drawn.notes());
    }

    @Test void aPlayersOwnHeadIsOneOfTheUsualOnes() {
        var id = new UUID(-5, 77);          // the game gives this one "ari"
        var faces = new ItemPainter(files).faces(Icon.head(id), new ArrayList<>());
        assertEquals("minecraft:entity/player/slim/ari", faces.getFirst().texture());
        assertEquals(List.of("A player's own skin only shows in the game. The picture has one of the game's usual ones"), draw(Icon.head(id)).notes());
        assertEquals(0, asked.get());
    }

    @Test void aCustomItemCanBeAHead() throws Exception {
        skins.put(SKIN, skin(64, RED, 0));
        Files.createDirectories(folder.resolve("looks"));
        Files.writeString(folder.resolve("looks/nexo.json"), "{\"packs\":[],\"items\":{\"nexo:trophy\":{\"item\":\"minecraft:player_head\",\"skin\":\"" + SKIN + "\"}}}");
        files.textures(folder.resolve("looks"));
        assertTrue(red(middle(Icon.of("nexo:trophy"))));
    }
}
