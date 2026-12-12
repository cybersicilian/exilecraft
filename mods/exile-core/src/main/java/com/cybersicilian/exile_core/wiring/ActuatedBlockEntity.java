package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** An actuated block stepped aside (#3388): it keeps the block it stands in for, to put back when its wire goes dark. */
@KeepsState.Exempt("Wiring's stand-in: it holds the block it stepped aside for and puts it back when the wire goes dark; it has no item.")
public final class ActuatedBlockEntity extends BlockEntity {
    private BlockState held = Blocks.STONE.defaultBlockState();

    public ActuatedBlockEntity(BlockPos pos, BlockState state) {
        super(Wiring.ACTUATED_BE.get(), pos, state);
    }

    /** The block this ghost stands in for. */
    public BlockState held() { return held; }

    void hold(BlockState state) {
        held = state;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("held", NbtUtils.writeBlockState(held));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("held")) held = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("held"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
