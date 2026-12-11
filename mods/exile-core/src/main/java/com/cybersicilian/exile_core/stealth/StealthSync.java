package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The player's own Stealth meter, 0..1, and their stealth eye's level ({@code StealthEye}), 0..1, sent to their client
 * when either changes; the client draws the meter as shadow and the eye over the crosshair.
 */
public record StealthSync(float meter, float eye) implements CustomPacketPayload {
    public static final Type<StealthSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stealth"));
    public static final StreamCodec<FriendlyByteBuf, StealthSync> CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, StealthSync::meter, ByteBufCodecs.FLOAT, StealthSync::eye, StealthSync::new).cast();

    /** The local player's meter (client side); 0 until the server says. */
    static volatile float client;
    /** The local player's stealth eye (client side); 0 until the server says. */
    static volatile float clientEye;

    public static float clientMeter() { return client; }

    public static float clientEye() { return clientEye; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
