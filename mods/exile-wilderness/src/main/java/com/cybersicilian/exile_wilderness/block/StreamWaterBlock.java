package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.client.stream.StreamEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * Running water: plain water (the same fluid, a source a bucket takes) that remembers which way its stream runs. The
 * drainage lays it in every stream and along the top of every river, so the water shows the flowing texture turned downstream and carries
 * whatever floats in it, a boat someone rides included, by vanilla's own fluid push (StreamFlowMixin hands the stored
 * direction to FlowingFluid.getFlow). Water it spreads, and water a bucket puts back, is plain water.
 */
public final class StreamWaterBlock extends LiquidBlock {
    /** Which way the water runs: Channel's sixteen headings, 0 east (+x), counting toward south (+z). */
    public static final IntegerProperty FLOW = IntegerProperty.create("flow", 0, 15);
    private static final Vec3[] HEADINGS = new Vec3[16];

    static {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            HEADINGS[i] = new Vec3(Math.cos(a), 0, Math.sin(a));
        }
    }

    public StreamWaterBlock(Properties properties) {
        super(Fluids.WATER, properties);
        registerDefaultState(defaultBlockState().setValue(FLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLOW);
    }

    /** The unit vector the water runs along. */
    public static Vec3 flow(BlockState state) {
        return HEADINGS[state.getValue(FLOW)];
    }

    /**
     * Running water's life, on the client only (StreamEffects): its murmur, spray and foam where it falls and a fall's
     * roar, bubbles and drifting leaves and twigs on the current.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        StreamEffects.animate(state, level, pos, random);
    }
}
