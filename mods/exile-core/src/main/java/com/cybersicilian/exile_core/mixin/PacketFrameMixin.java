package com.cybersicilian.exile_core.mixin;

import com.mojang.logging.LogUtils;
import com.cybersicilian.exile_core.net.SplitFrames;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.neoforged.neoforge.network.filters.GenericPacketSplitter;
import net.neoforged.neoforge.network.payload.FrozenRegistryPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep NeoForge's negotiated splitter, ordering, and receiver limits intact (#3708). */
@Mixin(value = GenericPacketSplitter.class, remap = false)
abstract class PacketFrameMixin {
    // 21.1.267 assumes zlib will shrink an 8 MiB packet below the 3-byte frame boundary.
    // Even without compression its 2 MiB limit is one byte too high. Cap both SizeLimits
    // inputs so NeoForge still computes its own split-envelope allowance from the new size.
    @ModifyConstant(method = "<clinit>", require = 2, allow = 2, expect = 2, constant = {
            @Constant(intValue = CompressionDecoder.MAXIMUM_COMPRESSED_LENGTH),
            @Constant(intValue = CompressionDecoder.MAXIMUM_UNCOMPRESSED_LENGTH)
    })
    private static int exile$boundFrame(int limit) {
        return SplitFrames.limit(limit);
    }

    // NeoForge computes part count from readableBytes(), but the final slice from array().length.
    // A growing Netty buffer usually has spare capacity. Never append that slack to the packet.
    @Redirect(method = "encode(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;Ljava/util/List;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/FriendlyByteBuf;array()[B"))
    private byte[] exile$exactPacket(FriendlyByteBuf buf, ChannelHandlerContext ctx, Packet<?> packet, List<Object> out) {
        Object id = switch (packet) {
            case ClientboundCustomPayloadPacket p when p.payload() instanceof FrozenRegistryPayload r -> r.registryName();
            case ClientboundCustomPayloadPacket p -> p.payload().type().id();
            case ServerboundCustomPayloadPacket p -> p.payload().type().id();
            case ClientboundRegistryDataPacket p -> p.registry().location();
            default -> packet.type().id();
        };
        LogUtils.getLogger().info("Splitting {} ({}) at {} encoded bytes", packet.type(), id, buf.readableBytes());
        return SplitFrames.bytes(buf);
    }
}
