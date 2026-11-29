package com.cybersicilian.exile_tinkers.act0.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ground clutter: a loose rock or a few fallen sticks lying on the ground, the first things a newcomer picks up.
 * Breaks at a touch and drops what it is (loot tables); falls apart when the ground under it goes. A loose rock is
 * also an item: sneak-use it on the ground to lay it down for knapping (see {@code knapping/KnapEvents}). World
 * generation puts the rock of whatever stone lies under the soil ({@link LooseRockFeature}).
 */
public class GroundClutterBlock extends Block {
    public static final MapCodec<GroundClutterBlock> CODEC = simpleCodec(GroundClutterBlock::new);
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 3, 12);

    public GroundClutterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
