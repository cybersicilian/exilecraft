package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The found rifts sent to their finder ({@link RiftFinds}, #3352), for the star chart's layer to draw. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class RiftFindsNet {
    /** The most rifts one list carries. */
    public static final int MOST = 256;

    private RiftFindsNet() {}

    /** One found rift: where it stands and its Reach (as {@link Reach#ordinal()}). */
    public record Entry(BlockPos pos, int reach) {
        public static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.VAR_INT, Entry::reach, Entry::new);

        /** Its Reach, or null for an ordinal this side doesn't know. */
        public Reach reachOrNull() {
            Reach[] all = Reach.values();
            return reach >= 0 && reach < all.length ? all[reach] : null;
        }
    }

    /** Every rift the player has found that still stands (overworld positions); replaces what the client held. */
    public record Shown(List<Entry> rifts) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(ExileFrontier.id("rift_finds"));
        public static final StreamCodec<ByteBuf, Shown> CODEC = StreamCodec.composite(
                Entry.CODEC.apply(ByteBufCodecs.list(MOST)), Shown::rifts, Shown::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Whether Act 10's broken sky (cracks, wrong stars, moving Hollow Star light) is active in the overworld (#2379). */
    public record SkyState(boolean broken) implements CustomPacketPayload {
        public static final Type<SkyState> TYPE = new Type<>(ExileFrontier.id("broken_sky"));
        public static final StreamCodec<ByteBuf, SkyState> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SkyState::broken, SkyState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client's startup; a server never sets it. */
    public static volatile Consumer<Shown> onShown = s -> {};
    public static volatile Consumer<SkyState> onSky = s -> {};

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        var reg = e.registrar("1");
        reg.playToClient(Shown.TYPE, Shown.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShown.accept(msg)));
        reg.playToClient(SkyState.TYPE, SkyState.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onSky.accept(msg)));
    }
}
