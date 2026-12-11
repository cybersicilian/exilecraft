package com.cybersicilian.exile_frontier.dissonance;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Sour soil, turf or stone (#3003): on a random tick it may sour one block it touches ({@link SourSpread}). */
public class SourBlock extends Block {
    public SourBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SourSpread.from(level, pos, random);
    }
}
