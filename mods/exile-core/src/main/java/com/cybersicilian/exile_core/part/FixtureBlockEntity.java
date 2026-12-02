package com.cybersicilian.exile_core.part;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A block entity that only moves its block's parts (a drawer, a page, a needle) and keeps nothing. */
@KeepsState.Exempt("keeps nothing: it only moves the block's parts")
public class FixtureBlockEntity extends BlockEntity implements Moves {
    private final PartState parts;

    public FixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int parts) {
        super(type, pos, state);
        this.parts = new PartState(parts);
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("parts")) parts.read(tag);
    }
}
