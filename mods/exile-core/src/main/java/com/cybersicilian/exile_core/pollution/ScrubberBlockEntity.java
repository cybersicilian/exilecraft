package com.cybersicilian.exile_core.pollution;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marks a scrubber for the emitter scan; holds nothing. */
public final class ScrubberBlockEntity extends BlockEntity {
    public ScrubberBlockEntity(BlockPos pos, BlockState state) { super(PollutionRegistry.SCRUBBER_BE.get(), pos, state); }
}
