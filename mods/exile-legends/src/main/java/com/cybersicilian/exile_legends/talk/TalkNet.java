package com.cybersicilian.exile_legends.talk;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The two messages of a conversation: the server offers options, the client picks one. */
public final class TalkNet {
    private TalkNet() {}

    /** Server to client: open the talk parchment for this entity with these option ids. */
    public record Open(int entity, String name, List<String> options) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends", "talk_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Open::entity, ByteBufCodecs.STRING_UTF8, Open::name,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Open::options, Open::new);

        @Override public Type<Open> type() { return TYPE; }
    }

    /** Client to server: the player said this. The server checks it again before acting. */
    public record Choose(int entity, String option) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends", "talk_choose"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Choose::entity, ByteBufCodecs.STRING_UTF8, Choose::option, Choose::new);

        @Override public Type<Choose> type() { return TYPE; }
    }
}
