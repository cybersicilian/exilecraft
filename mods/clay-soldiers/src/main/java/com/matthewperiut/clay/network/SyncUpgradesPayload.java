package com.matthewperiut.clay.network;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import com.matthewperiut.clay.upgrade.Upgrades;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: a soldier gained or lost upgrades the renderer shows (leather, wool, glowstone). */
public record SyncUpgradesPayload(int entityId, boolean added, List<ResourceLocation> upgrades) implements CustomPacketPayload {
    public static final Type<SyncUpgradesPayload> TYPE = new Type<>(ClayMod.id("sync_upgrades"));
    public static final StreamCodec<ByteBuf, SyncUpgradesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncUpgradesPayload::entityId,
            ByteBufCodecs.BOOL, SyncUpgradesPayload::added,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncUpgradesPayload::upgrades,
            SyncUpgradesPayload::new);

    @Override
    public Type<SyncUpgradesPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, SyncUpgradesPayload::handle);
    }

    public static void send(SoldierDollEntity soldier, boolean added, ISoldierUpgrade upgrade) {
        if (!soldier.level().isClientSide()) {
            PacketDistributor.sendToPlayersTrackingEntity(soldier,
                    new SyncUpgradesPayload(soldier.getId(), added, List.of(upgrade.getUpgradeIdentifier())));
        }
    }

    private static void handle(SyncUpgradesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Entity entity = context.player().level().getEntity(payload.entityId());
            if (!(entity instanceof SoldierDollEntity soldier)) {
                return;
            }
            for (ResourceLocation id : payload.upgrades()) {
                ISoldierUpgrade upgrade = Upgrades.byId(id);
                if (upgrade == null) {
                    ClayMod.LOGGER.warn("Unknown soldier upgrade {}", id);
                } else if (payload.added()) {
                    soldier.addUpgrade(upgrade, new CompoundTag());
                    upgrade.onAdd(soldier);
                } else {
                    soldier.removeUpgrade(upgrade);
                    upgrade.onRemove(soldier);
                }
            }
        });
    }
}
