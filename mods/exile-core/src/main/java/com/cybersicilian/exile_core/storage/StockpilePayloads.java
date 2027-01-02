package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The stockpile's messages: its contents for the corner post's view, a take from it, and the rope a player holds. */
public final class StockpilePayloads {
    private StockpilePayloads() {}

    /** One kind in the view: the variant, how many are stored, and whether one sits on top (so it can be lifted). */
    public record Entry(ItemStack item, int count, boolean onTop) {}

    /** Server to client: open (or refresh) the view of the stockpile cornered by the post at {@code pos}; capacity includes crate allowances. */
    public record View(BlockPos pos, int used, int capacity, StockpileDimensions dimensions, List<Entry> entries) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stockpile_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeVarInt(m.used);
                    buf.writeVarInt(m.capacity);
                    StockpileDimensions d = m.dimensions;
                    buf.writeVarInt(d.width());
                    buf.writeVarInt(d.depth());
                    buf.writeVarInt(d.height());
                    buf.writeVarInt(d.cap());
                    buf.writeVarInt(0); // Preserve the packet layout for older clients.
                    buf.writeBoolean(d.own());
                    buf.writeVarInt(m.entries.size());
                    for (Entry e : m.entries) {
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e.item());
                        buf.writeVarInt(e.count());
                        buf.writeBoolean(e.onTop());
                    }
                },
                buf -> {
                    BlockPos pos = buf.readBlockPos();
                    int used = buf.readVarInt(), capacity = buf.readVarInt();
                    int width = buf.readVarInt(), depth = buf.readVarInt(), height = buf.readVarInt(), cap = buf.readVarInt();
                    buf.readVarInt(); // Former viewer level.
                    var dimensions = new StockpileDimensions(width, depth, height, cap, buf.readBoolean());
                    int n = buf.readVarInt();
                    List<Entry> entries = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        entries.add(new Entry(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readBoolean()));
                    }
                    return new View(pos, used, capacity, dimensions, entries);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: the rope player {@code holder} (an entity id) holds runs from the post at {@code post} into their
     * hand, or they hold none ({@code post} null). {@code maxSide} is how much ground their Construction lets a stockpile
     * cover each way, so the roping guide can tell a span that won't reach before it is tried.
     */
    public record HeldRope(int holder, @Nullable BlockPos post, int maxSide) implements CustomPacketPayload {
        public static final Type<HeldRope> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stockpile_held_rope"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HeldRope> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarInt(m.holder);
                    buf.writeBoolean(m.post != null);
                    if (m.post != null) buf.writeBlockPos(m.post);
                    buf.writeVarInt(m.maxSide);
                },
                buf -> {
                    int holder = buf.readVarInt();
                    BlockPos post = buf.readBoolean() ? buf.readBlockPos() : null;
                    return new HeldRope(holder, post, buf.readVarInt());
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Release only the sender's loose end. No player, position or item is supplied by the client. */
    public record ReleaseRope() implements CustomPacketPayload {
        public static final Type<ReleaseRope> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stockpile_release_rope"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ReleaseRope> CODEC = StreamCodec.unit(new ReleaseRope());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: lift one {@code item} (or a stack of it) off the top of the stockpile cornered by the post at {@code pos}. */
    public record Take(BlockPos pos, ItemStack item, boolean stack) implements CustomPacketPayload {
        public static final Type<Take> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stockpile_take"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Take> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    ItemStack.STREAM_CODEC.encode(buf, m.item);
                    buf.writeBoolean(m.stack);
                },
                buf -> new Take(buf.readBlockPos(), ItemStack.STREAM_CODEC.decode(buf), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
