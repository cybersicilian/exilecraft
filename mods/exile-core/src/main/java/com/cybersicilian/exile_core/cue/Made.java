package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Something made at a station, shown to everyone near (Ian, 2026-12-02: "Crafting tables like fletching tables should
 * show animations and popups"). The pieces that went in lift from where they lay and draw together over the block;
 * what they made then pops up there, turns once and is gone. Several made things burst outward from that spot, as a
 * tool on the grindstone comes apart into its parts. A station whose inputs came from crates or storage passes no
 * pieces, and only the popup shows. It is the crafting stump's finish ({@code crafting/client/StumpRenderer}) for
 * every other station, drawn by {@code cue.client.MadeRenderer}.
 */
public final class Made {
    private Made() {}

    /** One piece that went in, and where it lay, in world coordinates. */
    public record Piece(ItemStack stack, Vec3 at) {}

    /**
     * Server to client: the pieces, the spot over the block where they meet, what they made, and the entity whose hand
     * it then goes to ({@link #NOBODY}: it shrinks away where it is).
     */
    public record Show(Vec3 over, List<Piece> from, List<ItemStack> made, int taker) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "made"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(Show::write, Show::read);

        private static void write(RegistryFriendlyByteBuf buf, Show m) {
            vec(buf, m.over);
            buf.writeVarInt(m.from.size());
            for (Piece p : m.from) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.stack);
                vec(buf, p.at);
            }
            buf.writeVarInt(m.made.size());
            for (ItemStack s : m.made) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
            buf.writeVarInt(m.taker);
        }

        private static Show read(RegistryFriendlyByteBuf buf) {
            Vec3 over = vec(buf);
            int n = Math.min(buf.readVarInt(), MAX);
            List<Piece> from = new ArrayList<>(n);
            for (int i = 0; i < n; i++) from.add(new Piece(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), vec(buf)));
            int m = Math.min(buf.readVarInt(), MAX);
            List<ItemStack> made = new ArrayList<>(m);
            for (int i = 0; i < m; i++) made.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            return new Show(over, from, made, buf.readVarInt());
        }

        private static void vec(RegistryFriendlyByteBuf buf, Vec3 v) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }

        private static Vec3 vec(RegistryFriendlyByteBuf buf) {
            return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** No entity's id. */
    public static final int NOBODY = -1;
    /** At most this many pieces and made things in one show: a 3x3 grid's worth. */
    static final int MAX = 9;
    /** Who sees it: players within this many blocks. */
    static final double RANGE = 32;

    /** Set by the client renderer so this class never loads client code on a server. */
    public static volatile Consumer<Show> onShow = s -> {};

    static void register(PayloadRegistrar r) {
        r.playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShow.accept(msg)));
    }

    /** Shows {@code from} gathering at {@code over} and {@code made} popping up there, to every player near. */
    public static void show(ServerLevel level, Vec3 over, List<Piece> from, List<ItemStack> made) {
        show(level, over, from, made, null);
    }

    /** As above; what was made then flies to {@code taker}'s hand, for a station that hands it straight over. */
    public static void show(ServerLevel level, Vec3 over, List<Piece> from, List<ItemStack> made, @Nullable Entity taker) {
        List<Piece> pieces = new ArrayList<>();
        for (Piece p : from) if (!p.stack.isEmpty() && pieces.size() < MAX) pieces.add(new Piece(p.stack.copyWithCount(1), p.at));
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : made) if (!s.isEmpty() && out.size() < MAX) out.add(s.copyWithCount(1));
        if (pieces.isEmpty() && out.isEmpty()) return;
        Show show = new Show(over, pieces, out, taker == null ? NOBODY : taker.getId());
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(over) <= RANGE * RANGE) ToClient.send(p, show);
        }
    }
}
