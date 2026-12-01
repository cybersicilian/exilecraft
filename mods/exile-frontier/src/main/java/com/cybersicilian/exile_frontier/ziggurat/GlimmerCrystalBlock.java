package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A crystal that grows on the Sands' dunes and lights their twilight (light 8). It drops itself: a found light, not a
 * material, so it has no shard and no role to collide with (docs/ziggurat.md).
 */
public final class GlimmerCrystalBlock extends AmethystClusterBlock {
    public GlimmerCrystalBlock(Properties properties) {
        super(7.0F, 3.0F, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        GlintBlock.glint(level, pos, random, 3);
    }
}
