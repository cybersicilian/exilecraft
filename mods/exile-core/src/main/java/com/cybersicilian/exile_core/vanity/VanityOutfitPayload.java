package com.cybersicilian.exile_core.vanity;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client to server: the player clicked an outfit tab above the vanity strip, to wear that outfit ({@link Vanity#wearOutfit}). */
public record VanityOutfitPayload(int outfit) implements CustomPacketPayload {
    public static final Type<VanityOutfitPayload> TYPE = new Type<>(Vanity.id("vanity_outfit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VanityOutfitPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, VanityOutfitPayload::outfit, VanityOutfitPayload::new);

    void apply(ServerPlayer player) { Vanity.wearOutfit(player, outfit); }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
