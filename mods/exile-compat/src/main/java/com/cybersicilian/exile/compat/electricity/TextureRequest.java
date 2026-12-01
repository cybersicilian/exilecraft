package com.cybersicilian.exile.compat.electricity;

import com.cybersicilian.exile.compat.ExileCompat;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: sample these blocks' textures (registry ids) for Advanced Electricity's camera (#1265). */
public record TextureRequest(int[] blockIds) implements CustomPacketPayload {
    public static final Type<TextureRequest> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "camera_texture_request"));
    public static final StreamCodec<ByteBuf, TextureRequest> CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(CameraTextures.BATCH))
            .map(ids -> new TextureRequest(ids.stream().mapToInt(Integer::intValue).toArray()),
                    r -> java.util.Arrays.stream(r.blockIds()).boxed().toList());

    @Override
    public Type<TextureRequest> type() {
        return TYPE;
    }
}
