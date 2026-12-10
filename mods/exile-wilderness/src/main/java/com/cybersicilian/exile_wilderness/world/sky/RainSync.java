package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: rain began or stopped falling over the player (#1784). The pack's storms are local and known to the
 * server only ({@link Sky}), so the client's rainbow and wet-ground mist hear of it from here, when it changes.
 */
public record RainSync(boolean falling) implements CustomPacketPayload {
    public static final Type<RainSync> TYPE = new Type<>(ExileWilderness.id("rain_sync"));
    public static final StreamCodec<ByteBuf, RainSync> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, RainSync::falling, RainSync::new);
    /** Ticks between looks at the sky over a player. */
    private static final int EVERY = 20;
    private static final Map<UUID, Boolean> LAST = new ConcurrentHashMap<>();

    /** Client side: whether rain falls over the player, and the millis it last stopped (0 never). */
    private static volatile boolean raining;
    private static volatile long endedAt;

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, RainSync::handle);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(RainSync::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
    }

    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 3) return;
        BlockPos at = p.blockPosition();
        boolean now = Sky.precipitating(p.level(), at)
                && p.level().getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.RAIN;
        Boolean was = LAST.put(p.getUUID(), now);
        if (was != null ? was != now : now) PacketDistributor.sendToPlayer(p, new RainSync(now));
    }

    private static void handle(RainSync sync, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (raining && !sync.falling()) endedAt = System.currentTimeMillis();
            raining = sync.falling();
        });
    }

    /** Client side: seconds since rain stopped over the player; negative while it falls or if it never has. */
    public static double secondsSince() {
        return raining || endedAt == 0 ? -1 : (System.currentTimeMillis() - endedAt) / 1000.0;
    }

    /** Client side: forget the rain on leaving a world. */
    public static void clear() {
        raining = false;
        endedAt = 0;
    }

    @Override
    public Type<RainSync> type() { return TYPE; }
}
