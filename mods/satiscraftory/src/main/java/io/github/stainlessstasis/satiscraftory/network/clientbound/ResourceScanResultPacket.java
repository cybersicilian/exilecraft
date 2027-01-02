package io.github.stainlessstasis.satiscraftory.network.clientbound;

import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.client.resource_scanner.ClientResourceScanState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A resource scan's map (#1271): the ore count of one kind in each chunk of a square {@code radius} chunks round
 * {@code (originChunkX, originChunkZ)}, row by row from the north-west, -1 where the chunk was not loaded.
 * The local sample is the selected ore in the miner's column under the player, or an OreRichness status.
 */
public record ResourceScanResultPacket(String kind, int originChunkX, int originChunkZ, int radius, List<Integer> counts, int localOre)
        implements CustomPacketPayload {
    public static final Type<ResourceScanResultPacket> TYPE = new Type<>(Satiscraftory.id("resource_scan_result"));

    public static final StreamCodec<ByteBuf, ResourceScanResultPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ResourceScanResultPacket::kind,
            ByteBufCodecs.VAR_INT, ResourceScanResultPacket::originChunkX,
            ByteBufCodecs.VAR_INT, ResourceScanResultPacket::originChunkZ,
            ByteBufCodecs.VAR_INT, ResourceScanResultPacket::radius,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ResourceScanResultPacket::counts,
            ByteBufCodecs.VAR_INT, ResourceScanResultPacket::localOre,
            ResourceScanResultPacket::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ResourceScanResultPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientResourceScanState.setResults(packet));
    }
}
