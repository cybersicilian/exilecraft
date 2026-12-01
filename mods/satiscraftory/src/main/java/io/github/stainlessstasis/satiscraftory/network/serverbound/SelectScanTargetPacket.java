package io.github.stainlessstasis.satiscraftory.network.serverbound;

import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.item.ResourceScannerItem;
import io.github.stainlessstasis.satiscraftory.resource_scan.OreKinds;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/** The kind of ore picked on the scanner's radial, by name ({@code iron} for {@code #c:ores/iron}, #1271). */
public record SelectScanTargetPacket(String kind) implements CustomPacketPayload {
    public static final Type<SelectScanTargetPacket> TYPE = new Type<>(Satiscraftory.id("select_scan_target"));

    public static final StreamCodec<ByteBuf, SelectScanTargetPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SelectScanTargetPacket::kind,
            SelectScanTargetPacket::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SelectScanTargetPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;

        context.enqueueWork(() -> {
            if (!(player.getMainHandItem().getItem() instanceof ResourceScannerItem)) return;
            OreKinds.byName(packet.kind()).ifPresent(kind ->
                    ResourceScannerItem.performScan(player, player.serverLevel(), kind));
        });
    }
}
