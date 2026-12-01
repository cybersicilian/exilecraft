package com.cybersicilian.exile_core.technique;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: play (or fade out) an animation on a player, for that player and everyone tracking them. It
 * carries the animation itself, not the technique id, so clients need none of the server's technique data.
 *
 * @param entityId  the animated player's entity id
 * @param animation the playerAnimator animation id
 * @param priority  the layer to play it on
 * @param speed     playback speed
 * @param fade      fade-in ticks when playing, fade-out ticks when stopping
 * @param play      true to play, false to fade the layer out
 */
public record TechniquePayload(int entityId, ResourceLocation animation, int priority, float speed, int fade,
                               boolean play) implements CustomPacketPayload {
    public static final Type<TechniquePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "technique"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TechniquePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TechniquePayload::entityId,
            ResourceLocation.STREAM_CODEC, TechniquePayload::animation,
            ByteBufCodecs.VAR_INT, TechniquePayload::priority,
            ByteBufCodecs.FLOAT, TechniquePayload::speed,
            ByteBufCodecs.VAR_INT, TechniquePayload::fade,
            ByteBufCodecs.BOOL, TechniquePayload::play,
            TechniquePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
