package com.cybersicilian.exile_wilderness.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * drainage carving lays it in every stream, so the stream shows the flowing texture turned downstream and carries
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

    /** Open running water murmurs now and then, as flowing water does. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(64) == 0 && level.getBlockState(pos.above()).isAir()) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.WATER_AMBIENT,
                    SoundSource.BLOCKS, random.nextFloat() * 0.25F + 0.75F, random.nextFloat() + 0.5F, false);
        }
        super.animateTick(state, level, pos, random);
    }
}
