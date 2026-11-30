package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The continence fill (0..1) for the HUD, sent when it moves by a visible amount. */
public record ContinenceSync(float fill) implements CustomPacketPayload {
    public static final Type<ContinenceSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "continence"));

    public static final StreamCodec<FriendlyByteBuf, ContinenceSync> CODEC =
            ByteBufCodecs.FLOAT.map(ContinenceSync::new, ContinenceSync::fill).cast();

    /** The client's copy, read by the HUD. */
    public static volatile float clientFill;

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
