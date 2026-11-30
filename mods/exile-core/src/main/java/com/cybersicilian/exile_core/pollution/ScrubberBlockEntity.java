package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.keep.KeepsState;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marks a scrubber for the emitter scan; holds nothing. */
@KeepsState.Exempt("holds nothing; it only marks the scrubber for the emitter scan")
public final class ScrubberBlockEntity extends BlockEntity {
    public ScrubberBlockEntity(BlockPos pos, BlockState state) { super(PollutionRegistry.SCRUBBER_BE.get(), pos, state); }
}
