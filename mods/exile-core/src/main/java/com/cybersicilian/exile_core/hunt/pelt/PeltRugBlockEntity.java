package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Holds a rug's species as the item's own {@code exile_core:trophy} component, kept in {@link #components()} so the
 * trophy readers ({@code HuntTrophies.mountedAt}) find it. Clients get it too: the tinted rug is coloured from it.
 */
@KeepsState.Exempt("The species travels as the item's own trophy component, copied by the loot table; nothing else is saved.")
public final class PeltRugBlockEntity extends BlockEntity {
    public PeltRugBlockEntity(BlockPos pos, BlockState state) {
        super(Pelts.RUG_ENTITY.get(), pos, state);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** With the components, which {@link #saveCustomOnly} leaves out. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    /** A new species on the client: redraw, so the tint follows. */
    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        super.onDataPacket(net, pkt, registries);
        if (level != null && level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }
}
