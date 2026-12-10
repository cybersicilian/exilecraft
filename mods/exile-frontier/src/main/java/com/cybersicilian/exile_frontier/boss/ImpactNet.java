package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The wire for {@link BossImpact}: what a client is told when a blow lands near it, and the hooks the client side
 * ({@code client/ImpactClient}) fills in at startup, so this class never loads client code on a server.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ImpactNet {
    private ImpactNet() {
    }

    /** A camera shake of {@code strength} (0..1, already faded for the player's distance) easing out over {@code ticks}. */
    public record Shake(float strength, int ticks) implements CustomPacketPayload {
        public static final Type<Shake> TYPE = new Type<>(ExileFrontier.id("impact_shake"));
        public static final StreamCodec<ByteBuf, Shake> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Shake::strength, ByteBufCodecs.VAR_INT, Shake::ticks, Shake::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * A hit-stop: boss {@code boss} (an entity id) holds its body and clips for {@code ticks}; {@code struck} when the
     * player told is the one it hit, whose view punches away from it.
     */
    public record Stop(int boss, int ticks, boolean struck) implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(ExileFrontier.id("impact_stop"));
        public static final StreamCodec<ByteBuf, Stop> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Stop::boss, ByteBufCodecs.VAR_INT, Stop::ticks, ByteBufCodecs.BOOL, Stop::struck,
                Stop::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client's startup; a server never sets them. */
    public static volatile Consumer<Shake> onShake = s -> {};
    public static volatile Consumer<Stop> onStop = s -> {};
    /**
     * The clock GeckoLib plays a boss's clips on ({@link FrontierBoss#getTick}): its age, less any time a hit-stop
     * held it. The client's replaces this; the default is the age alone.
     */
    public static volatile ToDoubleFunction<FrontierBoss> clock = boss -> boss.tickCount;

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1")
                .playToClient(Shake.TYPE, Shake.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShake.accept(msg)))
                .playToClient(Stop.TYPE, Stop.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onStop.accept(msg)));
    }
}
