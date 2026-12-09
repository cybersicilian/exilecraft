package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The wanted stars a player has where they stand (docs/crime/realm.md), none to five, GTA style: the law (Exile
 * Commons) works them out and tells the client whenever they change; the location banner (Exile Wilderness) draws them.
 * Here in Core because neither of those depends on the other.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class WantedStars {
    /** Stars there can be. */
    public static final int MOST = 5;

    /** Server to client: the stars where you stand now. */
    public record Told(int stars) implements CustomPacketPayload {
        public static final Type<Told> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wanted_stars"));
        public static final StreamCodec<ByteBuf, Told> CODEC = ByteBufCodecs.VAR_INT.map(Told::new, Told::stars);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The client's: the last stars told, and when they last changed (wall-clock ms). */
    private static volatile int stars;
    private static volatile long changedAt;

    private WantedStars() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Told.TYPE, Told.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            int now = Math.clamp(msg.stars(), 0, MOST);
            if (now != stars) changedAt = System.currentTimeMillis();
            stars = now;
        }));
    }

    /** Tells {@code p}'s client its stars; false when it cannot hear (a mock or fake player). */
    public static boolean tell(ServerPlayer p, int stars) {
        return ToClient.send(p, new Told(stars));
    }

    /** On the client: the stars where you stand. */
    public static int stars() { return stars; }

    /** On the client: when the stars last changed, so the banner can show them afresh. */
    public static long changedAt() { return changedAt; }
}
