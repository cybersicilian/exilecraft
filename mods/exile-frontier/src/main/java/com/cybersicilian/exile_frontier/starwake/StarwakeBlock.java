package com.cybersicilian.exile_frontier.starwake;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Starwake loam, crust or slate (#2288): on a random tick it may overtake one neighbour it touches ({@link StarwakeSpread}). */
public class StarwakeBlock extends Block {
    public StarwakeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        StarwakeSpread.from(level, pos, random);
    }
}
