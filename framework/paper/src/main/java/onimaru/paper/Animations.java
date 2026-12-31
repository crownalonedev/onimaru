package onimaru.paper;

import onimaru.animation.Animation;
import onimaru.animation.AnimationFiles;
import onimaru.animation.AnimationMistakes;
import onimaru.animation.Burst;
import onimaru.animation.Ending;
import onimaru.animation.Facing;
import onimaru.animation.Lane;
import onimaru.animation.Noise;
import onimaru.animation.Point;
import onimaru.animation.Pose;
import onimaru.animation.Run;
import onimaru.animation.Shown;
import onimaru.animation.Timeline;
import onimaru.animation.Turn;
import onimaru.menu.Icon;
import onimaru.menu.Look;
import onimaru.menu.Thing;
import onimaru.text.Words;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.zip.ZipFile;

/** The animations of one plugin: its files, and everything that plays now. */
final class Animations implements Listener {
    /** On every display, so other plugins and tests can tell them apart. */
    static final String TAG = "onimaru_animation";
    private static final String FOLDER = "animations";
    /** How often it looks who came closer or went away, in ticks. */
    private static final int LOOK = 10;

    private final Onimaru onimaru;
    private final List<Playing> playing = new ArrayList<>();
    private boolean ticking;
    private final AnimationFiles jar = new Jar();
    private final Map<String, Animation> loaded = new HashMap<>();
    /** When each file in the plugin's folder was last changed. */
    private Map<String, Long> seen = Map.of();
    private final Set<String> reported = new HashSet<>();
    /** Who wants everything that plays only for them slower, from the command. */
    final Map<UUID, Double> speeds = new HashMap<>();

    Animations(Onimaru onimaru) { this.onimaru = onimaru; }

    /* ---------- files ---------- */
    /** The files inside the plugin. */
    private final class Jar implements AnimationFiles {
        private List<String> names;

        @Override public String read(String name) {
            try (var in = onimaru.plugin().getResource(FOLDER + "/" + name + ".json")) { return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { throw new UncheckedIOException(e); }
        }

        @Override public List<String> names() {
            if (names != null) return names;
            var source = onimaru.plugin().getClass().getProtectionDomain().getCodeSource();
            if (source == null || source.getLocation() == null) return names = List.of();
            try {
                var file = new File(source.getLocation().toURI());
                if (file.isDirectory()) return names = AnimationFiles.in(file.toPath().resolve(FOLDER)).names();
                try (var zip = new ZipFile(file)) { return names = zip.stream().map(e -> e.getName()).filter(n -> n.matches(FOLDER + "/[^/]+\\.json")).map(n -> n.substring(FOLDER.length() + 1, n.length() - 5)).sorted().toList(); }
            } catch (IOException | URISyntaxException | IllegalArgumentException e) { return names = List.of(); }
        }
    }

    private Path folder() { return onimaru.plugin().getDataFolder().toPath().resolve(FOLDER); }

    /** A file in the plugin's folder is used instead of the one inside the plugin. */
    private AnimationFiles files() {
        var own = AnimationFiles.in(folder());
        return new AnimationFiles() {
            @Override public String read(String name) { var text = name.matches("[\\w-]+") ? own.read(name) : null; return text != null ? text : jar.read(name); }
            @Override public List<String> names() { var all = new TreeSet<>(jar.names()); all.addAll(own.names()); return List.copyOf(all); }
        };
    }

    List<String> names() { return files().names(); }

    /** Reads it again when a file in the plugin's folder changed. When that one is broken, the one inside the plugin is used. */
    Animation find(String name) {
        var now = new HashMap<String, Long>();
        if (Files.isDirectory(folder())) for (var file : AnimationFiles.in(folder()).names()) now.put(file, folder().resolve(file + ".json").toFile().lastModified());
        if (!now.equals(seen)) { seen = now; loaded.clear(); reported.clear(); }
        var known = loaded.get(name);
        if (known != null) return known;
        Animation made;
        try { made = Animation.read(name, files()); } catch (AnimationMistakes mistakes) {
            if (seen.isEmpty() || jar.read(name) == null) throw mistakes;
            mistakes.problems().forEach(p -> warn(p + " Playing the one that came with the plugin."));
            made = Animation.read(name, jar);
        }
        loaded.put(name, made);
        return made;
    }

    /** Says what's wrong with any of them when the server starts, not when a player opens a crate. */
    void check() {
        for (var name : names()) {
            Animation one;
            try { one = find(name); } catch (AnimationMistakes mistakes) { mistakes.problems().forEach(this::warn); continue; }
            var uses = one.uses();
            for (var item : uses.items()) { var icon = Icon.of(item); if (!onimaru.packs().waiting(icon)) wrong(name, onimaru.items().problem(icon)); }
            for (var block : uses.blocks()) if (block(block) == null) wrong(name, "Minecraft has no block called " + block + ".");
            for (var particle : uses.particles()) wrong(name, particle(particle));
            for (var sound : uses.sounds()) wrong(name, sound(sound));
        }
    }

    private void wrong(String name, String problem) { if (problem != null) warn("In the animation " + name + ": " + problem); }
    private void warn(String problem) { if (reported.add(problem)) onimaru.plugin().getLogger().warning(problem); }

    private static BlockData block(String name) { try { return org.bukkit.Bukkit.createBlockData(name); } catch (IllegalArgumentException e) { return null; } }

    private static String sound(String name) {
        var key = NamespacedKey.fromString(name);
        if (key != null && (!key.getNamespace().equals(NamespacedKey.MINECRAFT) || Registry.SOUND_EVENT.get(key) != null)) return null;
        return "Minecraft has no sound called " + name + ".";
    }

    /** Why these particles can't be shown, or null. */
    private static String particle(String name) {
        var known = Registry.PARTICLE_TYPE.get(NamespacedKey.fromString(name));
        if (known == null) {
            var closest = Words.closest(name, Arrays.stream(Particle.values()).map(p -> p.getKey().getKey()).toList());
            return "Minecraft has no particles called " + name + "." + (closest == null ? "" : " Did you mean " + closest + "?");
        }
        return known.getDataType() == Void.class || known == Particle.DUST ? null : "The particles " + name + " need more than a file can say, so they aren't shown.";
    }

    Thing thing(ItemStack item) { return onimaru.items().thing(item); }

    /* ---------- playing ---------- */
    Playback play(Timeline timeline, Location where, Collection<? extends Player> players, double nearby, boolean loop, Consumer<Ending> over) {
        if (where.getWorld() == null) throw new IllegalArgumentException("An animation needs a place in a world.");
        var one = new Playing(timeline, where.clone(), players, nearby, loop, over);
        if (!onimaru.plugin().isEnabled()) one.run.stop(Ending.DISABLED);
        else if (!where.isChunkLoaded()) one.run.stop(Ending.UNLOADED);
        else if (nearby == 0 && one.audience.isEmpty()) one.run.stop(Ending.LEFT);
        else { playing.add(one); keepGoing(); }
        if (nearby == 0 && one.audience.size() == 1) one.run.speed(speeds.getOrDefault(one.audience.keySet().iterator().next(), 1d));
        return new Playback(one.run);
    }

    /** What started last of everything this player sees, or null. */
    Playback seenBy(UUID player) { return playing.reversed().stream().filter(p -> p.run.ending() == null && p.audience.containsKey(player)).findFirst().map(p -> new Playback(p.run)).orElse(null); }

    /** How many play now. */
    int count() { return playing.size(); }

    private void keepGoing() {
        if (ticking) return;
        ticking = true;
        onimaru.plugin().getServer().getScheduler().runTaskTimer(onimaru.plugin(), task -> {
            for (var one : List.copyOf(playing)) one.tick();
            playing.removeIf(p -> p.run.ending() != null);
            if (!playing.isEmpty()) return;
            ticking = false;
            task.cancel();
        }, 1, 1);
    }

    private void stop(Playing one, Ending why) {
        try { one.run.stop(why); } catch (RuntimeException problem) { onimaru.plugin().getLogger().log(Level.SEVERE, "The animation " + one.timeline.name() + " couldn't be cleaned up", problem); }
        playing.remove(one);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void quit(PlayerQuitEvent event) {
        speeds.remove(event.getPlayer().getUniqueId());
        for (var one : List.copyOf(playing)) if (one.audience.remove(event.getPlayer().getUniqueId()) != null && one.nearby == 0 && one.audience.isEmpty()) stop(one, Ending.LEFT);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void unload(ChunkUnloadEvent event) { for (var one : List.copyOf(playing)) if (one.in(event.getChunk())) stop(one, Ending.UNLOADED); }

    @EventHandler
    void disable(PluginDisableEvent event) { if (event.getPlugin() == onimaru.plugin()) for (var one : List.copyOf(playing)) stop(one, Ending.DISABLED); }

    /** One animation at one place, for some players. */
    private final class Playing implements Run.Stage {
        final Timeline timeline;
        final Location where;
        /** Nobody outside this list sees anything. */
        final Map<UUID, Player> audience = new LinkedHashMap<>();
        final double nearby;
        final Turn turn;
        final Run run;
        final List<Shape> shapes = new ArrayList<>();
        private int look;

        Playing(Timeline timeline, Location where, Collection<? extends Player> players, double nearby, boolean loop, Consumer<Ending> over) {
            this.timeline = timeline;
            this.where = where;
            this.nearby = nearby;
            where.setPitch(0);
            turn = Turn.degrees(0, -where.getYaw(), 0);
            for (var player : players) if (player.isOnline()) audience.put(player.getUniqueId(), player);
            run = new Run(timeline, this, loop, why -> {
                try { over.accept(why); } catch (RuntimeException problem) { onimaru.plugin().getLogger().log(Level.SEVERE, "What comes after the animation " + timeline.name() + " failed", problem); }
            });
        }

        void tick() {
            try {
                if (nearby > 0 && look++ % LOOK == 0) look();
                run.tick();
            } catch (RuntimeException problem) {
                onimaru.plugin().getLogger().log(Level.SEVERE, "The animation " + timeline.name() + " failed", problem);
                stop(this, Ending.FAILED);
            }
        }

        /** Who is close enough. Someone has to go a bit farther than the edge to leave, so it doesn't blink there. */
        private void look() {
            for (var player : where.getWorld().getPlayers()) {
                double far = player.getLocation().distance(where);
                if (far <= nearby && audience.putIfAbsent(player.getUniqueId(), player) == null) shapes.forEach(s -> player.showEntity(onimaru.plugin(), s.display));
            }
            for (var player : List.copyOf(audience.values())) if (player.getWorld() != where.getWorld() || player.getLocation().distance(where) > nearby + 4) {
                audience.remove(player.getUniqueId());
                shapes.forEach(s -> player.hideEntity(onimaru.plugin(), s.display));
            }
        }

        boolean in(Chunk chunk) { return in(chunk, where) || shapes.stream().anyMatch(s -> in(chunk, s.display.getLocation())); }
        private boolean in(Chunk chunk, Location at) { return at.getWorld() == chunk.getWorld() && at.getBlockX() >> 4 == chunk.getX() && at.getBlockZ() >> 4 == chunk.getZ(); }

        private Location place(Point at) { var p = turn.of(at); return where.clone().add(p.x(), p.y(), p.z()); }

        @Override public Run.Prop add(Lane lane, Pose pose) {
            Class<? extends Display> kind = lane.text() ? TextDisplay.class : lane.block() ? BlockDisplay.class : ItemDisplay.class;
            var display = where.getWorld().spawn(lane.facing() == Facing.FIXED ? where : place(pose.at()), kind, d -> {
                d.setPersistent(false);                                 // never saved, so a crash can't leave it behind
                d.setVisibleByDefault(false);
                d.addScoreboardTag(TAG);
                d.setViewRange(0);
                d.setBillboard(switch (lane.facing()) { case FIXED -> Display.Billboard.FIXED; case PLAYER -> Display.Billboard.CENTER; case UPRIGHT -> Display.Billboard.VERTICAL; });
                if (lane.bright()) d.setBrightness(new Display.Brightness(15, 15));
                if (d instanceof ItemDisplay item) item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                if (d instanceof TextDisplay text) { text.setShadowed(true); text.setBackgroundColor(Color.fromARGB(0)); text.setLineWidth(1_000); }
                d.setTransformation(transformation(lane, pose));
            });
            var shape = new Shape(lane, display, pose.at());
            shapes.add(shape);
            for (var player : audience.values()) player.showEntity(onimaru.plugin(), display);
            return shape;
        }

        @Override public void burst(Burst b) {
            if (particle(b.type()) != null) { warn("In the animation " + timeline.name() + ": " + particle(b.type())); return; }
            var particle = Registry.PARTICLE_TYPE.get(NamespacedKey.fromString(b.type()));
            var at = place(b.position());
            var spread = turn.of(b.spread());
            var data = b.color() == null ? null : new Particle.DustOptions(Color.fromRGB(b.color().rgb()), (float) b.size());
            for (var player : audience.values()) if (player.getWorld() == where.getWorld()) player.spawnParticle(particle, at.getX(), at.getY(), at.getZ(), b.count(), Math.abs(spread.x()), Math.abs(spread.y()), Math.abs(spread.z()), b.speed(), data);
        }

        @Override public void noise(Noise n) {
            var at = place(n.position());
            for (var player : audience.values()) if (player.getWorld() == where.getWorld()) player.playSound(at, n.type(), SoundCategory.BLOCKS, (float) n.volume(), (float) n.pitch());
        }

        /** One display entity. */
        private final class Shape implements Run.Prop {
            final Lane lane;
            final Display display;
            private Point at;

            Shape(Lane lane, Display display, Point at) { this.lane = lane; this.display = display; this.at = at; }

            @Override public void show(Shown shown) {
                switch (shown) {
                    case null -> { display.setViewRange(0); return; }
                    case Shown.Item item -> ((ItemDisplay) display).setItemStack(stack(item));
                    case Shown.Block block -> {
                        var data = block(block.name());
                        if (data == null) warn("In the animation " + timeline.name() + ": Minecraft has no block called " + block.name() + ". Showing stone instead.");
                        ((BlockDisplay) display).setBlock(data != null ? data : Material.STONE.createBlockData());
                    }
                    case Shown.Words words -> ((TextDisplay) display).text(Component.join(JoinConfiguration.newlines(), words.lines().stream().map(l -> onimaru.items().text(l)).toList()));
                }
                display.setViewRange((float) Math.max(1, nearby / 64));
            }

            @Override public void move(Pose to, int ticks) {
                if (lane.facing() != Facing.FIXED && !to.at().equals(at)) { at = to.at(); if (ticks == 0) display.setTeleportDuration(0); display.teleport(place(at)); }
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(ticks);
                display.setTransformation(transformation(lane, to));
            }

            /** The game gets a new place before the new time for it, so the time has to be there a tick early. */
            @Override public void ready(int ticks) { if (lane.facing() != Facing.FIXED && display.getTeleportDuration() != ticks) display.setTeleportDuration(ticks); }

            @Override public void remove() { shapes.remove(this); display.remove(); }
            @Override public boolean there() { return display.isValid(); }
        }
    }

    private ItemStack stack(Shown.Item item) { return item.real() instanceof ItemStack real ? real.clone() : onimaru.items().item(new Look.Slot(item.icon(), List.of(), Look.Role.values()[0], Set.of())); }

    /** The game hangs blocks from a corner and shows the back of items. Something that faces the player is moved as a whole, or it would swing around with the camera. */
    private static Transformation transformation(Lane lane, Pose pose) {
        var self = lane.facing() == Facing.FIXED ? pose : new Pose(Point.ZERO, pose.turn(), pose.size());
        var at = lane.block() ? self.corner() : self.at();
        var turn = pose.turn();
        return new Transformation(vector(at), new Quaternionf(turn.x(), turn.y(), turn.z(), turn.w()), vector(pose.size()), lane.text() || lane.block() ? new Quaternionf() : new Quaternionf(0, 1, 0, 0));
    }

    private static Vector3f vector(Point p) { return new Vector3f((float) p.x(), (float) p.y(), (float) p.z()); }
}
