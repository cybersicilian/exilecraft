package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A ward: a crystal obelisk that afflicts anyone near it until it is shattered by strikes (docs/ziggurat.md). It can't
 * be mined; each strike, or arrow, cracks it once ({@link #HITS}), and at its floor's count it shatters. What it does
 * is its floor's to say ({@link ZigguratWards}), so one block serves every kind.
 */
public final class WardBlock extends Block {
    public static final IntegerProperty HITS = IntegerProperty.create("hits", 0, 7);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public WardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HITS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HITS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ZigguratRegistry.GLINT.get(), pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
                pos.getY() + random.nextDouble() * 1.4, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
                0.0, 0.02, 0.0);
    }
}
