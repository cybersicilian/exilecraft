package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.Turned;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.joml.Quaternionf;

/**
 * A thing taken off a station flies from where it stood into the taker's hand (#3571), the way back of a piece that
 * glides on ({@code worktop/Settling}). Only a picture of it flies: the station puts the real thing in the inventory
 * at once, as if this weren't here. Everyone near sees it. Drawn by {@code cue.client.HandedRenderer}.
 *
 * <p>A {@code worktop/Worktop} station takes its piece with the taker named; a cranked station has it from
 * {@code work/CrankedBlockEntity.handOut}; any other {@link Shows} block gives what it showed to {@link #fly}.
 */
public final class Handed {
    private Handed() {}

    /** One thing as it stood, as an item's fixed pose draws it: its middle in the world, its turn and its scale. */
    public record Piece(ItemStack stack, Vec3 at, Quaternionf turn, float scale) {}

    /** Server to client: the entity whose hand they fly to, and the things that do. */
    public record Fly(int taker, List<Piece> pieces) implements CustomPacketPayload {
        public static final Type<Fly> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "handed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fly> CODEC = StreamCodec.of(Fly::write, Fly::read);

        private static void write(RegistryFriendlyByteBuf buf, Fly m) {
            buf.writeVarInt(m.taker);
            buf.writeVarInt(m.pieces.size());
            for (Piece p : m.pieces) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.stack);
                buf.writeVec3(p.at);
                buf.writeQuaternion(p.turn);
                buf.writeFloat(p.scale);
            }
        }

        private static Fly read(RegistryFriendlyByteBuf buf) {
            int taker = buf.readVarInt(), n = Math.min(buf.readVarInt(), MAX);
            List<Piece> pieces = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                pieces.add(new Piece(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVec3(), buf.readQuaternion(), buf.readFloat()));
            }
            return new Fly(taker, pieces);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** At most this many things in one flight (a full tray's heaps), and this many flights a tick on the whole server. */
    static final int MAX = 16, FLIGHTS = 16;

    /** Set by the client renderer so this class never loads client code on a server. */
    public static volatile Consumer<Fly> onFly = f -> {};

    /** The tick last flown in, and the flights in it. Server thread only. */
    private static int tick, flown;

    static void register(PayloadRegistrar r) {
        r.playToClient(Fly.TYPE, Fly.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onFly.accept(msg)));
    }

    /** What a {@link Shows} block at {@code pos} showed, off to {@code taker}. */
    public static void fly(Entity taker, BlockPos pos, BlockState state, List<Shows.Shown> shown) {
        fly(taker, shown.stream().map(s -> piece(pos, state, s)).toList());
    }

    /** {@code pieces} off to {@code taker}'s hand, for every player near. */
    public static void fly(Entity taker, List<Piece> pieces) {
        if (!(taker.level() instanceof ServerLevel level) || taker instanceof FakePlayer) return;
        List<Piece> out = new ArrayList<>();
        for (Piece p : pieces) {
            if (!p.stack.isEmpty() && out.size() < MAX) out.add(new Piece(p.stack.copyWithCount(1), p.at, p.turn, p.scale));
        }
        if (out.isEmpty() || !room(level.getServer().getTickCount())) return;
        Fly fly = new Fly(taker.getId(), out);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(out.getFirst().at) <= Made.RANGE * Made.RANGE) ToClient.send(p, fly);
        }
    }

    private static boolean room(int now) {
        if (now != tick) {
            tick = now;
            flown = 0;
        }
        return flown++ < FLIGHTS;
    }

    /** Where and how {@code part/client PartRenderer} draws {@code s}. */
    private static Piece piece(BlockPos pos, BlockState state, Shows.Shown s) {
        Quaternionf turn = new Quaternionf().rotateY((180 - Turned.facing(state).toYRot() + s.yRot()) * Mth.DEG_TO_RAD)
                .rotateX(s.xRot() * Mth.DEG_TO_RAD).rotateZ(s.zRot() * Mth.DEG_TO_RAD);
        return new Piece(s.stack(), Turned.spot(pos, state, s.x(), s.y(), s.z()), turn, s.scale());
    }
}
