package com.cybersicilian.exile_legends.book;

import com.cybersicilian.exile_legends.ExileLegends;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the Chronicle's recent lines, newest first, already rendered, for the book to show. */
public record ChroniclePages(List<String> lines) implements CustomPacketPayload {
    public static final Type<ChroniclePages> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "chronicle_pages"));
    public static final StreamCodec<ByteBuf, ChroniclePages> CODEC = ByteBufCodecs.STRING_UTF8
            .apply(ByteBufCodecs.list(BookPages.MAX_ENTRIES))
            .map(ChroniclePages::new, ChroniclePages::lines);

    @Override
    public Type<ChroniclePages> type() {
        return TYPE;
    }
}
