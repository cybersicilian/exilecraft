package io.github.stainlessstasis.satiscraftory.network.serverbound;

import io.github.stainlessstasis.manifold.util.Cues;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.building.BuildingCatalog;
import io.github.stainlessstasis.satiscraftory.building.BuildGunItem;
import io.github.stainlessstasis.satiscraftory.progression.TierUnlocks;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SelectBuildingPacket(ResourceLocation buildingItemId) implements CustomPacketPayload {
    public static final Type<SelectBuildingPacket> TYPE = new Type<>(Satiscraftory.id("select_building"));

    public static final StreamCodec<io.netty.buffer.ByteBuf, SelectBuildingPacket> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, SelectBuildingPacket::buildingItemId,
            SelectBuildingPacket::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SelectBuildingPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;

        context.enqueueWork(() -> {
            if (!(player.getMainHandItem().getItem() instanceof BuildGunItem)) return;

            BuildingCatalog.BuildingEntry entry = BuildingCatalog.byId(packet.buildingItemId()).orElse(null);
            if (entry == null) return;

            boolean unlocked = TierUnlocks.isUnlockedOnServer(player.level().getServer(), entry.unlock());
            if (!unlocked) {
                Cues.no(player); // not unlocked yet: the gun knocks in the hands
                return;
            }

            if (!TierUnlocks.isTierReachedOnServer(player.level().getServer(), entry.tier())) {
                Cues.no(player); // tier not reached
                return;
            }

            BuildGunItem.setSelectedBlock(player, entry.id());
        });
    }
}