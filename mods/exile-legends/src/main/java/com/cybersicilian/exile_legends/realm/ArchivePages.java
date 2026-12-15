package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: one bound volume of the Archive (#1428), as its paragraphs in reading order. The client lays them
 * out on book pages with its own font; a paragraph that is only {@link #BREAK} starts a new page. Links in a paragraph
 * are click events that ask the server for another volume ({@code /archive ...}).
 */
public record ArchivePages(List<Component> blocks) implements CustomPacketPayload {
    /** A paragraph that turns the page. */
    public static final String BREAK = "\f";
    /** The most paragraphs one volume carries. */
    public static final int MOST = 600;

    public static final Type<ArchivePages> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "archive_pages"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArchivePages> CODEC = ComponentSerialization.STREAM_CODEC
            .apply(ByteBufCodecs.list(MOST)).map(ArchivePages::new, ArchivePages::blocks);

    public ArchivePages {
        blocks = List.copyOf(blocks.size() > MOST ? blocks.subList(0, MOST) : blocks);
    }

    @Override
    public Type<ArchivePages> type() {
        return TYPE;
    }
}
