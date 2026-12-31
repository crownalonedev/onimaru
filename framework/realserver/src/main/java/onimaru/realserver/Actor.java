package onimaru.realserver;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A player without a game: the server treats it like a real one, and it remembers what its game would have been told. */
final class Actor {
    /** A display as its game knows it. */
    static final class Seen {
        final int id;
        final EntityType<?> type;
        /** Ticks for the next change of place, as the game knows them now. */
        int glide;
        /** What {@code glide} was at every change of place. */
        final List<Integer> glides = new ArrayList<>();
        int changes;
        Seen(int id, EntityType<?> type) { this.id = id; this.type = type; }
    }

    private static final int GLIDE = 10;                                    // the number of teleport_duration in the game's data
    private final ServerPlayer player;
    final String name;
    /** Displays in its world now, and all it ever knew. */
    final Map<Integer, Seen> now = new HashMap<>();
    final List<Seen> ever = new ArrayList<>();
    int sounds, particles, packets;

    /** Joins the server. */
    Actor(String name, Location at) {
        this.name = name;
        var server = MinecraftServer.getServer();
        var profile = new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name);
        player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new Line(), player, CommonListenerCookie.createInitial(profile, false));
        bukkit().teleport(at);
    }

    Player bukkit() { return player.getBukkitEntity(); }

    /** Shift-clicks a slot of the open menu. The slots of the menu come first, then its own items. */
    void shiftClick(int slot) {
        var menu = player.containerMenu;
        player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) slot, (byte) 0, ClickType.QUICK_MOVE, Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
    }

    /** Like closing the game. */
    void quit() { player.connection.onDisconnect(new DisconnectionDetails(Component.literal("Quit"))); }

    private void hear(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) { bundle.subPackets().forEach(this::hear); return; }
        packets++;
        switch (packet) {
            case ClientboundAddEntityPacket add when add.getType() == EntityType.ITEM_DISPLAY || add.getType() == EntityType.BLOCK_DISPLAY || add.getType() == EntityType.TEXT_DISPLAY -> { var seen = new Seen(add.getId(), add.getType()); now.put(add.getId(), seen); ever.add(seen); }
            case ClientboundRemoveEntitiesPacket gone -> gone.getEntityIds().forEach((int id) -> now.remove(id));
            case ClientboundSetEntityDataPacket data when now.containsKey(data.id()) -> { var seen = now.get(data.id()); seen.changes++; for (var value : data.packedItems()) if (value.id() == GLIDE) seen.glide = (Integer) value.value(); }
            case ClientboundEntityPositionSyncPacket move when now.containsKey(move.id()) -> { var seen = now.get(move.id()); seen.glides.add(seen.glide); }
            case ClientboundMoveEntityPacket move when move.hasPosition() && move.getEntity(player.level()) != null && now.containsKey(move.getEntity(player.level()).getId()) -> { var seen = now.get(move.getEntity(player.level()).getId()); seen.glides.add(seen.glide); }
            case ClientboundSoundPacket sound when sound.getSource() == net.minecraft.sounds.SoundSource.BLOCKS -> sounds++;       // not the sheep
            case ClientboundLevelParticlesPacket dust -> particles++;
            default -> { }
        }
    }

    /** A connection that goes nowhere. */
    private final class Line extends Connection {
        Line() { super(PacketFlow.SERVERBOUND); channel = new EmbeddedChannel(); address = new InetSocketAddress("127.0.0.1", 1); }
        @Override public void send(Packet<?> packet) { hear(packet); }
        @Override public void send(Packet<?> packet, ChannelFutureListener after) { hear(packet); }
        @Override public void send(Packet<?> packet, ChannelFutureListener after, boolean flush) { hear(packet); }
        @Override public boolean isConnected() { return true; }
        @Override public void setReadOnly() { }
    }
}
