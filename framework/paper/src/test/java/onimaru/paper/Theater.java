package onimaru.paper;

import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.*;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.*;
import java.util.function.Consumer;

/** What the pretend server is missing: displays that nobody sees until they're shown to someone. */
final class Theater {
    private Theater() { }

    static final class World extends WorldMock {
        private final ServerMock server;
        World(ServerMock server) { this.server = server; setName("world"); }

        @Override public <T extends Entity> T spawn(Location at, Class<T> kind, Consumer<? super T> before) {
            EntityMock made = kind == ItemDisplay.class ? new Item(server) : kind == BlockDisplay.class ? new Block(server) : kind == TextDisplay.class ? new Words(server) : null;
            if (made == null) return super.spawn(at, kind, before);
            made.setLocation(at.clone());
            before.accept(kind.cast(made));
            server.registerEntity(made);
            return kind.cast(made);
        }
    }

    static final class Item extends ItemDisplayMock {
        private boolean visible = true;
        Item(ServerMock server) { super(server, UUID.randomUUID()); }
        @Override public void setVisibleByDefault(boolean v) { visible = v; }
        @Override public boolean isVisibleByDefault() { return visible; }
        private Billboard billboard = Billboard.FIXED;
        @Override public void setBillboard(Billboard b) { billboard = b; }
        @Override public Billboard getBillboard() { return billboard; }
    }
    static final class Block extends BlockDisplayMock {
        private boolean visible = true;
        Block(ServerMock server) { super(server, UUID.randomUUID()); }
        @Override public void setVisibleByDefault(boolean v) { visible = v; }
        @Override public boolean isVisibleByDefault() { return visible; }
        private Billboard billboard = Billboard.FIXED;
        @Override public void setBillboard(Billboard b) { billboard = b; }
        @Override public Billboard getBillboard() { return billboard; }
    }
    static final class Words extends TextDisplayMock {
        private boolean visible = true;
        Words(ServerMock server) { super(server, UUID.randomUUID()); }
        @Override public void setVisibleByDefault(boolean v) { visible = v; }
        @Override public boolean isVisibleByDefault() { return visible; }
        private Billboard billboard = Billboard.FIXED;
        @Override public void setBillboard(Billboard b) { billboard = b; }
        @Override public Billboard getBillboard() { return billboard; }
    }

    static final class Watcher extends PlayerMock {
        private final Set<UUID> shown = new HashSet<>();
        Watcher(ServerMock server, String name) { super(server, name, UUID.nameUUIDFromBytes(name.getBytes())); }
        @Override public void showEntity(Plugin plugin, Entity entity) { shown.add(entity.getUniqueId()); }
        @Override public void hideEntity(Plugin plugin, Entity entity) { shown.remove(entity.getUniqueId()); }
        @Override public boolean canSee(Entity entity) { return entity instanceof Display ? entity.isVisibleByDefault() || shown.contains(entity.getUniqueId()) : super.canSee(entity); }
    }
}
