package com.cybersicilian.exile_genomics.library;

import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The seed library's board traffic (#2684). */
public final class LibraryPayloads {
    private LibraryPayloads() {}

    /**
     * Server to client: the lines the library at {@code pos} holds. {@code show}: stand the board up (an empty-hand
     * use); otherwise only rewrite one already standing (after a put or a take).
     */
    public record View(BlockPos pos, boolean show, List<HolderLines.Line> lines) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "seed_library_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, View::pos,
                ByteBufCodecs.BOOL, View::show,
                HolderLines.Line.STREAM.apply(ByteBufCodecs.list()), View::lines,
                View::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Client to server: hand out the line that holds {@code item} (one of it, compared with its components): a seed
     * packet of it, or with {@code stack} (sneaking) one loose stack.
     */
    public record Take(BlockPos pos, ItemStack item, boolean stack) implements CustomPacketPayload {
        public static final Type<Take> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "seed_library_take"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Take> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Take::pos,
                ItemStack.STREAM_CODEC, Take::item,
                ByteBufCodecs.BOOL, Take::stack,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
