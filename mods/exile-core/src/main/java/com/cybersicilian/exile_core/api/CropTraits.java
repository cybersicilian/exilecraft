package com.cybersicilian.exile_core.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one planted crop can do beyond its block's tags (#54): Exile Genomics installs the live answers from each crop's
 * genes ({@link ExileServices#installCropTraits}). Exile Core's field rules ({@code world.FieldWater}) ask it next to
 * the {@code crops/frost_hardy} and {@code crops/dry} tags. Without Genomics no crop has either.
 */
public interface CropTraits {
    CropTraits NONE = new CropTraits() {};

    /** The crop at {@code pos} grows through frost. */
    default boolean frostHardy(ServerLevel level, BlockPos pos, BlockState state) { return false; }

    /** The crop at {@code pos} grows unwatered in a dry place, like a dry-band crop. */
    default boolean droughtHardy(ServerLevel level, BlockPos pos, BlockState state) { return false; }
}
