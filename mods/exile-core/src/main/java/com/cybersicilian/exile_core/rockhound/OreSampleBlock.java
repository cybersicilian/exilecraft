package com.cybersicilian.exile_core.rockhound;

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
 * A surface ore sample (#792): a few pebbles of an ore lying on the ground over a shallow vein of it, the Act 0 rung
 * of the ore-cue ladder (docs/progression/signatures.md). Breaks at a touch and drops itself (loot table), so it can
 * be carried home as proof of what lies under that ground; falls apart when the ground under it goes. Exile
 * Wilderness's {@code ore_sample} feature lays it down, reading the ore blocks worldgen placed.
 */
public class OreSampleBlock extends Block {
    public static final MapCodec<OreSampleBlock> CODEC = simpleCodec(OreSampleBlock::new);
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 2, 12);

    public OreSampleBlock(Properties properties) {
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
