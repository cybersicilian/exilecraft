package com.cybersicilian.exile_core.part;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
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

    /** Moves a part of the fixture at {@code pos} once ({@link PartState#pulse}), if one stands there. */
    public static void pulse(Level level, BlockPos pos, int part) {
        if (level.getBlockEntity(pos) instanceof FixtureBlockEntity be) be.parts.pulse(be, part);
    }

    /** Sets where a part of the fixture at {@code pos} stands ({@link PartState#set}), if one stands there. */
    public static void set(Level level, BlockPos pos, int part, float share) {
        if (level.getBlockEntity(pos) instanceof FixtureBlockEntity be) be.parts.set(be, part, share);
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
