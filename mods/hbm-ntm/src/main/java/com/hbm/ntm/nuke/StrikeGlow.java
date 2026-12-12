package com.hbm.ntm.nuke;

import com.hbm.ntm.HbmNtm;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server to client: a strike's glow (#3412). Sent with the flash to every player within {@link NukeDevice#FLASH_REACH},
 * so a client far past the mushroom cloud's tracking range still sees the sky turn orange and fade over the cloud's
 * life ({@code client/StrikeSky}). Only the column matters: the glow is a horizon tint, not a light.
 */
public record StrikeGlow(int x, int z, int radius) implements CustomPacketPayload {
    public static final Type<StrikeGlow> TYPE = new Type<>(HbmNtm.id("strike_glow"));
    public static final StreamCodec<FriendlyByteBuf, StrikeGlow> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StrikeGlow::x, ByteBufCodecs.VAR_INT, StrikeGlow::z, ByteBufCodecs.VAR_INT, StrikeGlow::radius,
            StrikeGlow::new);

    @Override
    public Type<StrikeGlow> type() { return TYPE; }

    /** The handler names the client class only inside its body, so a dedicated server never loads it. */
    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> com.hbm.ntm.client.StrikeSky.add(msg))));
    }
}
