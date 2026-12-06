package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client to server: the player clicked a vanity row's eye, to hide that row or show it again ({@link Vanity#toggle}). */
public record VanityHidePayload(int place) implements CustomPacketPayload {
    public static final Type<VanityHidePayload> TYPE = new Type<>(Vanity.id("vanity_hide"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VanityHidePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, VanityHidePayload::place, VanityHidePayload::new);

    public static VanityHidePayload of(Place p) { return new VanityHidePayload(p.ordinal()); }

    void apply(ServerPlayer player) {
        if (place >= 0 && place < VanityItems.PLACES) Vanity.toggle(player, Place.values()[place]);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
