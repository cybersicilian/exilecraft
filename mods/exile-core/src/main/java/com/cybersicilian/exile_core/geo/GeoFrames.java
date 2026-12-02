package com.cybersicilian.exile_core.geo;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The globe's frames by dimension (docs/globe.md § Coordinates): which dimensions map the overworld's sphere and how,
 * so places are shown as latitude, longitude and altitude ({@link Geo}). The mod that owns the globe (Exile
 * Wilderness) publishes them when the server starts, and every player gets them on login. A dimension without a frame
 * (off the globe, or a world without the sphere) keeps showing x, y and z.
 */
public final class GeoFrames {
    private static final StreamCodec<ByteBuf, Geo.Frame> FRAME = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Geo.Frame::pole, ByteBufCodecs.VAR_INT, Geo.Frame::datum, Geo.Frame::new);

    /** Every frame the server knows, sent whole on login and whenever they are published. */
    public record Sync(Map<ResourceLocation, Geo.Frame> frames) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "geo_frames"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ByteBufCodecs
                .<ByteBuf, ResourceLocation, Geo.Frame, Map<ResourceLocation, Geo.Frame>>map(HashMap::new,
                        ResourceLocation.STREAM_CODEC, FRAME)
                .map(Sync::new, Sync::frames);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static volatile Map<ResourceLocation, Geo.Frame> server = Map.of();
    private static volatile Map<ResourceLocation, Geo.Frame> client = Map.of();
    /** Bumped whenever either side's frames change, so caches keyed on them know to look again. */
    private static volatile int version;

    private GeoFrames() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Sync.TYPE, Sync.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> {
                    client = Map.copyOf(msg.frames());
                    version++;
                })));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                ToClient.send(sp, new Sync(server));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            server = Map.of();
            version++;
        });
    }

    /** Sets the world's frames and sends them to everyone online. */
    public static void publish(MinecraftServer srv, Map<ResourceLocation, Geo.Frame> frames) {
        server = Map.copyOf(frames);
        version++;
        Sync sync = new Sync(server);
        for (ServerPlayer player : srv.getPlayerList().getPlayers()) {
            ToClient.send(player, sync);
        }
    }

    /** The server's frame for a dimension, or null when it is off the globe. */
    public static @Nullable Geo.Frame server(ResourceKey<Level> dimension) {
        return server.get(dimension.location());
    }

    /** The frame the server sent this client for a dimension, or null when it is off the globe (or none came). */
    public static @Nullable Geo.Frame client(ResourceLocation dimension) {
        return client.get(dimension);
    }

    /** Forgets the last server's frames (on leaving it). */
    public static void clearClient() {
        client = Map.of();
        version++;
    }

    /** Changes whenever the frames on either side do. */
    public static int version() {
        return version;
    }
}
