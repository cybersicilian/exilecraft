package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The Sands' ground: sand in every way (it falls, smelts to glass, is tagged sand) that glitters where it's open. */
public final class ScintillantSandBlock extends ColoredFallingBlock {
    public ScintillantSandBlock(Properties properties) {
        super(new ColorRGBA(0xC6B0E4FF), properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        GlintBlock.glint(level, pos, random, 16);
    }
}
