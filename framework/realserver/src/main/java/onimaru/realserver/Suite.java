package onimaru.realserver;

import io.papermc.paper.datacomponent.DataComponentTypes;
import onimaru.animation.Animation;
import onimaru.animation.AnimationFiles;
import onimaru.animation.Ending;
import onimaru.animation.Lane;
import onimaru.menu.Click;
import onimaru.menu.Icon;
import onimaru.menu.Menu;
import onimaru.menu.Thing;
import onimaru.paper.Onimaru;
import onimaru.paper.Playback;
import onimaru.text.Shade;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/** What has to be true for animations and heads on a real server. The story runs on a thread of its own and asks the server for one thing at a time. */
public final class Suite extends JavaPlugin {
    private static final String TAG = "onimaru_animation", CONTROL = "left_on_purpose";
    private static final int CRASH = 400;                                   // the x of what plays during the crash
    private Onimaru onimaru;
    private World world;
    private int failed;

    @Override public void onEnable() {
        onimaru = Onimaru.start(this);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            world = Bukkit.getWorlds().getFirst();
            var story = new Thread(() -> { try { if (System.getProperty("part").equals("play")) play(); else after(); } catch (Throwable problem) { getLogger().log(Level.SEVERE, "The story stopped", problem); write("FAILED  The story stopped: " + problem); Runtime.getRuntime().halt(1); } });
            story.start();
        }, 60);
    }

    /* ---------- the story ---------- */
    private void play() {
        test("One player sees all of it, and nothing is left", () -> {
            var ann = join("Ann", 0);
            var ends = new ArrayList<Ending>();
            now(() -> onimaru.animation("crate").fill("prize", new ItemStack(Material.NETHERITE_SWORD)).fill("name", "Netherite Sword").whenOver(ends::add).play(at(0), ann.bukkit()));
            ticks(80);
            is("displays in the game", 3, ann.now.size());
            ticks(60);
            is("displays it was told about", 3, ann.ever.size());
            is("sounds", 14, ann.sounds);
            is("bursts of particles", 2, ann.particles);
            is("endings", List.of(Ending.FINISHED), ends);
            nothingLeft(ann);
            leave(ann);
        });
        test("The time for a glide arrives before the glide", () -> {
            var ann = join("Ann", 0);
            now(() -> onimaru.animation("level_up").fill("level", "7").play(at(0), ann.bukkit()));
            ticks(80);
            for (var lane : Animation.read("level_up", files()).fill(java.util.Map.of("level", "7")).lanes()) {
                var wanted = glides(lane);
                var kind = lane.text() ? net.minecraft.world.entity.EntityType.TEXT_DISPLAY : net.minecraft.world.entity.EntityType.ITEM_DISPLAY;
                // The server also repeats where something is when it appears, and once every 60 ticks.
                var heard = ann.ever.stream().filter(s -> s.type == kind).map(s -> s.glides.subList(1, Math.min(s.glides.size(), 1 + wanted.size()))).toList();
                check("glides of " + lane.name() + ": " + wanted + " isn't one of " + heard, heard.contains(wanted));
            }
            leave(ann);
        });
        test("Someone else doesn't see what isn't for them", () -> {
            Actor ann = join("Ann", 0), ben = join("Ben", 1);
            var one = now(() -> onimaru.animation("slice").play(at(0), ann.bukkit()));
            ticks(20);
            is("Ann sees", 3, ann.now.size());
            is("Ben sees", 0, ben.ever.size());
            is("Ben hears", 0, ben.sounds);
            now(() -> { one.cancel(); return null; });
            ticks(3);
            nothingLeft(ann, ben);
            leave(ann, ben);
        });
        test("Quitting midway", () -> {
            var ann = join("Ann", 0);
            var ends = new ArrayList<Ending>();
            now(() -> onimaru.animation("slice").whenOver(ends::add).play(at(0), ann.bukkit()));
            ticks(20);
            is("displays on the server", 3, onServer());
            leave(ann);
            is("displays on the server right after", 0, onServer());
            is("endings", List.of(Ending.LEFT), ends);
            var again = join("Ann", 0);
            ticks(20);
            is("displays after joining again", 0, again.ever.size());
            leave(again);
        });
        test("Quitting midway while someone else is watching", () -> {
            Actor ann = join("Ann", 0), ben = join("Ben", 1);
            var ends = new ArrayList<Ending>();
            now(() -> onimaru.animation("slice").whenOver(ends::add).play(at(0), ann.bukkit(), ben.bukkit()));
            ticks(20);
            leave(ann);
            ticks(5);
            is("Ben still sees", 3, ben.now.size());
            ticks(50);
            is("endings", List.of(Ending.FINISHED), ends);
            nothingLeft(ben);
            leave(ben);
        });
        test("Coming closer and walking away", () -> {
            Actor ann = join("Ann", 0), ben = join("Ben", 40);
            var one = now(() -> onimaru.animation("slice").loop().playNearby(at(0), 16));
            ticks(20);
            is("Ann sees", 3, ann.now.size());
            is("Ben sees from far away", 0, ben.now.size());
            now(() -> ben.bukkit().teleport(at(3)));
            ticks(15);
            is("Ben sees up close", 3, ben.now.size());
            now(() -> ben.bukkit().teleport(at(40)));
            ticks(15);
            is("Ben sees after leaving", 0, ben.now.size());
            now(() -> { one.cancel(); return null; });
            ticks(3);
            nothingLeft(ann, ben);
            leave(ann, ben);
        });
        test("Paused, slow and jumping", () -> {
            var ann = join("Ann", 0);
            var one = now(() -> onimaru.animation("slice").play(at(0), ann.bukkit()));
            ticks(12);
            now(() -> { one.pause(); return null; });
            ticks(3);
            int before = ann.ever.stream().mapToInt(s -> s.changes).sum(), tick = one.tick();
            ticks(30);
            is("changes while it's paused", 0, ann.ever.stream().mapToInt(s -> s.changes).sum() - before);
            is("tick", tick, one.tick());
            now(() -> { one.jump(40); one.speed(.5); one.resume(); return null; });
            ticks(10);
            check("half speed is about tick 45, not " + one.tick(), Math.abs(one.tick() - 45) <= 1);
            ticks(40);
            nothingLeft(ann);
            leave(ann);
        });
        test("The chunk unloads", () -> {
            var ann = join("Ann", 0);
            var far = at(2_000);
            var ends = new ArrayList<Ending>();
            now(() -> { far.getChunk().addPluginChunkTicket(this); return null; });
            ticks(20);
            now(() -> onimaru.animation("slice").loop().whenOver(ends::add).playNearby(far, 16));
            ticks(20);
            is("displays on the server", 3, onServer());
            now(() -> { far.getChunk().removePluginChunkTicket(this); return null; });
            for (int i = 0; i < 60 && ends.isEmpty(); i++) ticks(10);
            is("endings", List.of(Ending.UNLOADED), ends);
            now(() -> { far.getChunk().addPluginChunkTicket(this); return null; });
            ticks(20);
            is("displays after it loads again", 0, onServer());
            now(() -> { far.getChunk().removePluginChunkTicket(this); return null; });
            leave(ann);
        });
        test("The biggest one, until the end", () -> {
            var ann = join("Ann", 0);
            ticks(60);
            double idle = busy(60);
            var ends = new ArrayList<Ending>();
            now(() -> onimaru.animation("sunset_cut").fill("sword", new ItemStack(Material.IRON_SWORD)).fill("name", "Sunsplitter").whenOver(ends::add).playInFrontOf(ann.bukkit()));
            ticks(100);
            int most = onServer();
            check("at least 30 displays at once, not " + most, most >= 30);
            double full = busy(60);
            write("        " + most + " displays for one player: " + Math.round(idle * 100) / 100d + " ms for each tick without, " + Math.round(full * 100) / 100d + " ms with it.");
            ticks(150);
            is("endings", List.of(Ending.FINISHED), ends);
            nothingLeft(ann);
            leave(ann);
        });
        test("Twenty at once, five players, two of them quit", () -> {
            var actors = new ArrayList<Actor>();
            for (int i = 0; i < 5; i++) actors.add(join("P" + i, i));
            ticks(60);
            double idle = busy(60);
            var ends = new ArrayList<Ending>();
            int before = actors.getFirst().packets;
            var names = List.of("crate", "slice", "level_up");
            now(() -> { for (int i = 0; i < 20; i++) { var one = onimaru.animation(names.get(i % 3)); if (i % 3 == 0) one.fill("prize", "diamond").fill("name", "Diamond"); if (i % 3 == 2) one.fill("level", "7"); running.add(one.loop().whenOver(ends::add).playNearby(at(0).add(i % 5 * 2 - 4, 0, i / 5 * 2 - 4), 32)); } return null; });
            ticks(40);
            int most = onServer();
            check("at least 40 displays at once, not " + most, most >= 40);
            double full = busy(100);
            write("        Work for each tick: " + Math.round(idle * 100) / 100d + " ms without, " + Math.round(full * 100) / 100d + " ms with 20 animations and " + most + " displays. A tick has 50 ms.");
            write("        About " + (actors.getFirst().packets - before) / 140 + " messages a tick for each player.");
            check("less than 10 ms more for each tick", full - idle < 10);
            leave(actors.get(0), actors.get(1));
            ticks(10);
            is("endings after two quit", 0, ends.size());
            now(() -> { for (var one : List.copyOf(running)) one.cancel(); return null; });
            ticks(3);
            is("endings", 20, ends.size());
            nothingLeft(actors.get(2), actors.get(3), actors.get(4));
            leave(actors.get(2), actors.get(3), actors.get(4));
        });
        test("Heads with a skin stack, and go into item slots", () -> {
            var ann = join("Ann", 0);
            var icon = Icon.head("2e10ac999703c735bf7ba6da63f9842d415c5bde07a742f96f3060e11ccfa6c6");
            var viewer = onimaru.viewer(ann.bukkit());
            now(() -> { ann.bukkit().getInventory().clear(); viewer.give(Thing.of(icon, 2)); viewer.give(Thing.of(icon, 3)); return null; });
            var got = now(() -> Objects.requireNonNull(ann.bukkit().getInventory().getItem(0)).clone());
            is("item", Material.PLAYER_HEAD, got.getType());
            is("heads in one stack", 5, got.getAmount());
            var skin = got.getData(DataComponentTypes.PROFILE).properties().stream().findFirst().map(p -> new String(Base64.getDecoder().decode(p.getValue()), StandardCharsets.UTF_8)).orElse("");
            check("the skin is in " + skin, skin.contains("http://textures.minecraft.net/texture/" + icon.name()));
            now(() -> { viewer.open(v -> Menu.put("Heads", Shade.RED).slots(7).only(Thing::plain, "Only plain ones.").only(t -> t.icon().equals(icon), "Only that one.").cancel("You get it back.", Click::close).blocked("Nothing", d -> { }).build()); return null; });
            ticks(5);
            now(() -> { ann.shiftClick(ann.bukkit().getOpenInventory().getTopInventory().getSize() + 27); return null; });
            ticks(5);
            is("things in the slots", List.of(icon.id() + " 5 true"), now(() -> viewer.things().stream().map(t -> t.icon().id() + " " + t.amount() + " " + t.plain()).toList()));
            now(() -> { ann.bukkit().closeInventory(); return null; });
            ticks(5);
            is("heads after closing", 5, now(() -> ann.bukkit().getInventory().all(Material.PLAYER_HEAD).values().stream().mapToInt(ItemStack::getAmount).sum()));
            leave(ann);
        });
        // The next part of the story sees whether a crash leaves anything in the saved world.
        var ann = join("Ann", 0);
        now(() -> {
            at(CRASH).getChunk().addPluginChunkTicket(this);
            onimaru.animation("slice").loop().playNearby(at(CRASH), 16);
            world.spawn(at(CRASH), ItemDisplay.class, d -> { d.addScoreboardTag(CONTROL); d.setPersistent(true); });
            return null;
        });
        ticks(20);
        now(() -> { world.save(true); return null; });
        is("displays when it crashes", 3, onServer());
        write("        The server crashes now.");
        Runtime.getRuntime().halt(1);
    }

    /** After the crash. */
    private void after() {
        test("Nothing is left after a crash", () -> {
            now(() -> { at(CRASH).getChunk().addPluginChunkTicket(this); return null; });
            for (int i = 0; i < 40 && tagged(CONTROL) == 0; i++) ticks(5);
            is("displays that were left on purpose", 1, tagged(CONTROL));
            is("displays of the animation", 0, onServer());
        });
        test("Turning the plugin off midway", () -> {
            var ann = join("Ann", 0);
            var ends = new ArrayList<Ending>();
            now(() -> onimaru.animation("slice").whenOver(ends::add).play(at(0), ann.bukkit()));
            ticks(20);
            is("displays before", 3, onServer());
            int left = now(() -> { Bukkit.getPluginManager().disablePlugin(this); return count(TAG); });
            is("displays right after", 0, left);
            is("endings", List.of(Ending.DISABLED), ends);
        });
        write("END");
        Runtime.getRuntime().halt(0);
    }

    /* ---------- tools ---------- */
    private interface Part { void run() throws Exception; }

    private void test(String name, Part part) {
        int before = failed;
        try { part.run(); } catch (Exception | AssertionError problem) { failed++; getLogger().log(Level.SEVERE, name, problem); write("        " + problem); }
        write((failed == before ? "ok      " : "FAILED  ") + name);
        if (failed > before && isEnabled()) { now(() -> { for (var one : List.copyOf(running)) one.cancel(); for (var player : List.copyOf(Bukkit.getOnlinePlayers())) player.kick(); return null; }); ticks(5); }
    }

    private void is(String what, Object wanted, Object got) { check(what + ": " + got + ", not " + wanted, Objects.equals(wanted, got)); }
    private void check(String what, boolean right) { if (!right) { failed++; write("        " + what); } }

    private void nothingLeft(Actor... actors) {
        is("displays left on the server", 0, onServer());
        for (var actor : actors) is("displays left in the game of " + actor.name, 0, actor.now.size());
    }

    private final List<Playback> running = new ArrayList<>();

    /** Does something on the server's own thread and waits for it. */
    private <T> T now(Callable<T> what) {
        var done = new CompletableFuture<T>();
        Runnable run = () -> { try { var result = what.call(); if (result instanceof Playback one) running.add(one); done.complete(result); } catch (Throwable problem) { done.completeExceptionally(problem); } };
        net.minecraft.server.MinecraftServer.getServer().execute(run);
        return done.join();
    }

    private void ticks(int count) {
        var done = new CompletableFuture<Void>();
        Bukkit.getScheduler().runTaskLater(this, () -> done.complete(null), count);
        done.join();
    }

    /** The average work for each tick, in milliseconds. */
    private double busy(int ticks) {
        ticks(ticks);
        return now(() -> { var times = Bukkit.getTickTimes(); int at = Bukkit.getCurrentTick(); double all = 0; for (int i = 1; i <= ticks; i++) all += times[Math.floorMod(at - i, times.length)]; return all / ticks / 1e6; });
    }

    private Actor join(String name, int x) { var one = now(() -> new Actor(name, at(x).add(0, 0, 3))); ticks(20); return one; }
    private void leave(Actor... actors) { now(() -> { for (var actor : actors) actor.quit(); return null; }); }

    private Location at(int x) { return new Location(world, x + .5, world.getHighestBlockYAt(x, 0) + 1, .5); }
    private int onServer() { return tagged(TAG); }
    private int tagged(String tag) { return now(() -> count(tag)); }
    private int count(String tag) { return (int) world.getEntitiesByClass(Display.class).stream().filter(d -> d.getScoreboardTags().contains(tag)).count(); }

    private AnimationFiles files() {
        return new AnimationFiles() {
            @Override public String read(String name) { try (var in = getResource("animations/" + name + ".json")) { return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { throw new UncheckedIOException(e); } }
            @Override public List<String> names() { return List.of("level_up"); }
        };
    }

    /** The ticks of every move of something that faces the player, when its place changes enough for the server to say so at once. */
    private static List<Integer> glides(Lane lane) {
        var out = new ArrayList<Integer>();
        var last = lane.first().at();
        for (var move : lane.moves()) { if (move.to().at().minus(last).length() > .01) out.add(move.ticks()); last = move.to().at(); }
        return out;
    }

    private synchronized void write(String line) {
        getLogger().info(line);
        try { Files.writeString(Path.of("result.txt"), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
