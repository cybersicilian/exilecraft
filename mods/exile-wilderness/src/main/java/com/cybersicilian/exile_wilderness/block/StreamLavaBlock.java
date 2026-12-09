package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * Running lava: plain lava (the same fluid, a source a bucket takes) that remembers which way its flow runs, as
 * {@link StreamWaterBlock} does for water. The lava carving lays it in every lava stream (docs/worldgen.md § Lava), so
 * the lava shows the flowing texture turned downhill and pushes what falls in along it (StreamFlowMixin). Lava it
 * spreads, and lava a bucket puts back, is plain lava. Its pops, drips and crackle are vanilla's.
 */
public final class StreamLavaBlock extends LiquidBlock {
    public StreamLavaBlock(Properties properties) {
        super(Fluids.LAVA, properties);
        registerDefaultState(defaultBlockState().setValue(StreamWaterBlock.FLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(StreamWaterBlock.FLOW);
    }

    /** The unit vector the lava runs along. */
    public static Vec3 flow(BlockState state) {
        return StreamWaterBlock.flow(state);
    }
}
