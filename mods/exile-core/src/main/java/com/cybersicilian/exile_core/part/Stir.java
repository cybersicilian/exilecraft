package com.cybersicilian.exile_core.part;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A block's small physical answer to a hand (#3571): a crate thumps, a sack bulges, a wire quivers. For any block, with
 * or without a block entity or moving parts; one with parts of its own answers with those instead (a chest's lid,
 * {@link PartState#pulse}). Everyone near sees it. Drawn by part/client {@code Stirs}, which costs nothing at rest.
 *
 * <p>For what a hand does (or a worker in its place), never for a hopper's or a network's every move.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Stir {
    /** How it gives: a stiff box, something soft, a strand, and a strand that another one tugged. */
    public enum Kind { THUMP, BULGE, PLUCK, TUG }

    /** Server to client: the block that stirs, and how. */
    public record Show(BlockPos pos, Kind kind) implements CustomPacketPayload {
        private static final Kind[] KINDS = Kind.values();
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stir"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeByte(m.kind.ordinal());
                },
                buf -> new Show(buf.readBlockPos(), KINDS[Math.floorMod(buf.readByte(), KINDS.length)]));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Who is told: players this near (blocks), as far as a block's contents are drawn. */
    private static final double RANGE = 24;

    /** Set by the client renderer so this class never loads client code on a server. */
    public static volatile Consumer<Show> onShow = s -> {};

    private Stir() {}

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShow.accept(msg)));
    }

    /** The block at {@code pos} stirs for every player near. Does nothing on a client. */
    public static void at(Level level, BlockPos pos, Kind kind) {
        if (!(level instanceof ServerLevel sl)) return;
        Show show = new Show(pos.immutable(), kind);
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(pos.getCenter()) <= RANGE * RANGE) ToClient.send(p, show);
        }
    }
}
