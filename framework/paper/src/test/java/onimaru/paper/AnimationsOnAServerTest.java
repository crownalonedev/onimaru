package onimaru.paper;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.animation.AnimationMistakes;
import onimaru.animation.Ending;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AnimationsOnAServerTest {
    static final String REVEAL = """
        { "format": 1, "length": 40, "moments": { "land": 12 }, "preview": { "prize": "diamond", "name": "Diamond" },
          "tracks": {
            "prize": { "item": "{prize}", "position": [ { "at": 0, "to": [0, 3, 0] }, { "at": "land", "to": [1, 0.5, 0], "ease": "bounce-out" } ], "rotation": [ { "at": "land", "to": [0, 0, 0] }, { "at": 40, "to": [0, 360, 0] } ] },
            "stand": { "block": "gold_block", "scale": [ { "at": 0, "to": 0.5 } ], "position": [ { "at": 0, "to": [0, 0.25, 0] } ] },
            "label": { "text": [ { "at": 20, "to": "You got {name}!" } ], "position": [ { "at": 0, "to": [0, 1, 0] }, { "at": 40, "to": [0, 2, 0] } ] }
          },
          "particles": [ { "at": "land", "type": "crit", "count": 5 } ],
          "sounds": [ { "at": "land", "type": "block.anvil.land", "volume": 0.5 } ] }
        """;
    ServerMock server;
    WorldMock world;
    PlayerMock steve, alex;
    JavaPlugin plugin;
    Onimaru onimaru;
    final List<Ending> endings = new ArrayList<>();

    @BeforeEach void start() throws IOException {
        server = MockBukkit.mock();
        server.addWorld(world = new Theater.World(server));
        server.addPlayer(steve = new Theater.Watcher(server, "Steve"));
        server.addPlayer(alex = new Theater.Watcher(server, "Alex"));
        world.loadChunk(0, 0);
        for (var p : List.of(steve, alex)) p.teleport(new Location(world, 0, 5, 0));
        plugin = MockBukkit.createMockPlugin();
        file("reveal", REVEAL);
        onimaru = Onimaru.start(plugin);
    }
    @AfterEach void stop() { MockBukkit.unmock(); }

    void file(String name, String text) throws IOException {
        var file = plugin.getDataFolder().toPath().resolve("animations/" + name + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
    Location here() { return new Location(world, 0, 5, 0, 90, 30); }
    List<Display> displays() { return world.getEntities().stream().filter(e -> e instanceof Display).map(e -> (Display) e).toList(); }
    <T extends Display> T one(Class<T> kind) { return displays().stream().filter(kind::isInstance).map(kind::cast).findFirst().orElseThrow(); }
    void ticks(int n) { server.getScheduler().performTicks(n); }
    Performance reveal() { return onimaru.animation("reveal").fill("prize", new ItemStack(Material.EMERALD)).fill("name", "an Emerald").whenOver(endings::add); }

    @Test void playsForOnePlayer() {
        var playback = reveal().play(here(), steve);
        ticks(5);
        assertEquals(2, displays().size());
        var item = one(ItemDisplay.class);
        assertEquals(Material.EMERALD, item.getItemStack().getType());
        assertFalse(item.isPersistent());
        assertFalse(item.isVisibleByDefault());
        assertTrue(steve.canSee(item));
        assertFalse(alex.canSee(item));
        assertTrue(item.getInterpolationDuration() > 0);
        assertEquals(1, item.getViewRange());
        // A block sits around its middle, not beside it.
        assertEquals(-.25f, one(BlockDisplay.class).getTransformation().getTranslation().x, 1e-5);
        assertEquals(0, one(BlockDisplay.class).getTransformation().getTranslation().y, 1e-5);
        ticks(20);
        var label = one(TextDisplay.class);
        assertEquals("You got an Emerald!", PlainTextComponentSerializer.plainText().serialize(label.text()));
        assertEquals(Display.Billboard.CENTER, label.getBillboard());
        assertTrue(label.getLocation().getY() > 6);
        assertEquals(0, label.getTransformation().getTranslation().y);
        assertTrue(steve.getHeardSounds().stream().anyMatch(s -> s.getSound().contains("anvil.land")));
        assertFalse(alex.getHeardSounds().stream().anyMatch(s -> s.getSound().contains("anvil.land")));
        ticks(30);
        assertEquals(List.of(), displays());
        assertEquals(List.of(Ending.FINISHED), endings);
        assertFalse(playback.playing());
        assertEquals(0, onimaru.animations().count());
    }

    @Test void facesTheWayItIsPlayed() {
        reveal().play(here(), steve);
        ticks(30);
        var label = one(TextDisplay.class);
        assertEquals(0, label.getLocation().getX(), 1e-6);
        assertEquals(0, one(ItemDisplay.class).getLocation().getPitch());
        assertEquals(90, one(ItemDisplay.class).getLocation().getYaw());
    }

    @Test void nearbyFollowsWhoIsThere() {
        alex.teleport(new Location(world, 60, 5, 0));
        reveal().playNearby(here(), 32);
        ticks(5);
        var item = one(ItemDisplay.class);
        assertTrue(steve.canSee(item));
        assertFalse(alex.canSee(item));
        alex.teleport(here());
        steve.teleport(new Location(world, 60, 5, 0));
        ticks(12);
        assertTrue(alex.canSee(item));
        assertFalse(steve.canSee(item));
        steve.disconnect();
        alex.disconnect();
        ticks(40);
        assertEquals(List.of(Ending.FINISHED), endings);
        assertEquals(List.of(), displays());
    }

    @Test void cleansUpHoweverItEnds() {
        Map<Ending, Runnable> ends = new LinkedHashMap<>();
        Playback[] now = new Playback[1];
        ends.put(Ending.CANCELED, () -> now[0].cancel());
        ends.put(Ending.UNLOADED, () -> server.getPluginManager().callEvent(new ChunkUnloadEvent(here().getChunk())));
        ends.put(Ending.LEFT, () -> steve.disconnect());                    // last, because then Steve is gone
        ends.forEach((ending, run) -> {
            endings.clear();
            now[0] = reveal().play(here(), steve);
            ticks(25);
            assertEquals(3, displays().size());
            run.run();
            assertEquals(List.of(), displays(), ending.name());
            assertEquals(List.of(ending), endings);
            ticks(5);
            assertEquals(0, onimaru.animations().count());
        });
        endings.clear();
        reveal().play(here(), alex);
        ticks(5);
        one(ItemDisplay.class).remove();                                  // such as /kill
        ticks(2);
        assertEquals(List.of(), displays());
        assertEquals(List.of(Ending.UNLOADED), endings);
        endings.clear();
        reveal().play(here(), alex);
        ticks(5);
        server.getPluginManager().callEvent(new PluginDisableEvent(plugin));
        assertEquals(List.of(), displays());
        assertEquals(List.of(Ending.DISABLED), endings);
    }

    @Test void twoPlayersAndOneLeaves() {
        reveal().play(here(), steve, alex);
        ticks(5);
        steve.disconnect();
        ticks(5);
        assertEquals(2, displays().size());
        alex.disconnect();
        assertEquals(List.of(), displays());
        assertEquals(List.of(Ending.LEFT), endings);
    }

    @Test void whatComesAfterCanPlayAgainOrFail() {
        reveal().whenOver(e -> { throw new IllegalStateException("oops"); }).play(here(), steve);
        onimaru.animation("reveal").fill("prize", "stone").fill("name", "x").whenOver(e -> reveal().play(here(), steve)).play(here(), steve);
        ticks(50);
        assertEquals(2, displays().size());                                // the third one, before its text
        ticks(50);
        assertEquals(List.of(), displays());
        assertEquals(2, endings.size());
    }

    @Test void theCommandPausesSlowsAndJumps() throws IOException {
        steve.setOp(true);
        var playback = reveal().play(here(), steve);
        ticks(12);
        playback.pause();
        int at = playback.tick();
        ticks(50);
        assertEquals(at, playback.tick());
        playback.resume();
        playback.speed(.25);
        ticks(20);
        assertEquals(at + 5, playback.tick());
        playback.jump(39);
        assertEquals(39, playback.tick());
        assertEquals(3, displays().size());
        playback.speed(1);
        ticks(5);
        assertFalse(playback.playing());
        assertEquals(List.of(), displays());
    }

    @Test void changedFilesAndMistakes() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> onimaru.animation("reveal").fill("prize", "stone").play(here(), steve));
        assertTrue(assertThrows(AnimationMistakes.class, () -> onimaru.animation("revel")).getMessage().contains("Did you mean \"reveal\"?"));
        assertThrows(AnimationMistakes.class, () -> onimaru.animation("../config"));
        file("other", "{\"format\":1,\"length\":5,\"tracks\":{\"a\":{\"item\":\"dimond\"},\"b\":{\"block\":\"nothing_here\"}},\"sounds\":[{\"at\":0,\"type\":\"block.anvil.lnd\"}],\"particles\":[{\"at\":0,\"type\":\"crti\"}]}");
        var log = new ArrayList<String>();
        plugin.getLogger().addHandler(new java.util.logging.Handler() {
            public void publish(java.util.logging.LogRecord r) { log.add(r.getMessage()); }
            public void flush() { }
            public void close() { }
        });
        onimaru.animations().check();
        assertTrue(log.contains("In the animation other: Minecraft has no item called dimond. Did you mean diamond?"), log.toString());
        assertTrue(log.contains("In the animation other: Minecraft has no block called nothing_here."), log.toString());
        assertTrue(log.contains("In the animation other: Minecraft has no particles called crti. Did you mean crit?"), log.toString());
        assertTrue(log.contains("In the animation other: Minecraft has no sound called block.anvil.lnd."), log.toString());
        onimaru.animation("other").play(here(), steve);
        ticks(3);
        assertEquals(Material.PAPER, one(ItemDisplay.class).getItemStack().getType());
        ticks(10);
        assertEquals(List.of(), displays());
    }

    public static class Tool extends JavaPlugin {
        Onimaru onimaru;
        @Override public void onEnable() { onimaru = Onimaru.start(this); onimaru.command(onimaru.animationTool("test.animations")); }
    }

    @Test void theCommandWorksOnWhatThePluginPlays() throws IOException {
        var tool = MockBukkit.load(Tool.class);
        plugin = tool;
        onimaru = tool.onimaru;
        file("reveal", REVEAL);
        steve.setOp(true);
        java.util.function.Supplier<Playback> play = () -> { var show = onimaru.animation("reveal"); onimaru.animations().find("reveal").preview().forEach(show::fill); return show.play(steve.getLocation(), steve); };
        var show = play.get();
        ticks(5);
        steve.performCommand("animation pause");
        assertTrue(show.paused());
        int at = show.tick();
        ticks(20);
        assertEquals(at, show.tick());
        steve.performCommand("animation jump 30");
        assertEquals(30, show.tick());
        steve.performCommand("animation slow 0.25");
        assertEquals(.25, show.speed());
        steve.performCommand("animation play reveal");
        assertTrue(show.playing());                                         // looking at one doesn't take away the plugin's
        steve.performCommand("animation stop");
        steve.performCommand("animation stop");
        assertFalse(show.playing());
        assertEquals(.25, play.get().speed());                              // the next one is slow too
    }

    @Test void theCommandHoldsJumpsAndSlowsDown() throws IOException {
        var tool = MockBukkit.load(Tool.class);
        plugin = tool;
        onimaru = tool.onimaru;
        file("reveal", REVEAL);
        steve.performCommand("animation play reveal");
        ticks(5);
        assertEquals(0, displays().size());                                 // not for everyone
        steve.setOp(true);
        steve.performCommand("animation play reveal");
        ticks(5);
        assertEquals(2, displays().size());
        steve.performCommand("animation jump 30");
        ticks(100);
        assertEquals(3, displays().size());                                 // it holds there
        steve.performCommand("animation slow 0.1");
        steve.performCommand("animation pause");
        ticks(60);
        assertEquals(3, displays().size());                                 // six ticks further
        ticks(60);
        assertEquals(0, displays().size());
        steve.performCommand("animation play reveal");
        ticks(20);
        steve.performCommand("animation stop");
        assertEquals(0, displays().size());
        ticks(1);
        assertEquals(0, onimaru.animations().count());
    }
}
