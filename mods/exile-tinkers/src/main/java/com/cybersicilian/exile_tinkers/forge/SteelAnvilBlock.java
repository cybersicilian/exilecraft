package com.cybersicilian.exile_tinkers.forge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The steel anvil: a forging anvil only (combining gear moves to the Tinkers modifier worktable, Materials tab), so it
 * has no menu and does not fall or chip. Its tier is data ({@code exile/forging/anvils.json}); it is the one anvil
 * that works steel. Shape and model follow the vanilla anvil's.
 */
public class SteelAnvilBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<SteelAnvilBlock> CODEC = simpleCodec(SteelAnvilBlock::new);
    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 4, 14);
    private static final VoxelShape X = Shapes.or(BASE, Block.box(3, 4, 4, 13, 5, 12), Block.box(4, 5, 6, 12, 10, 10),
            Block.box(0, 10, 3, 16, 16, 13));
    private static final VoxelShape Z = Shapes.or(BASE, Block.box(4, 4, 3, 12, 5, 13), Block.box(6, 5, 4, 10, 10, 12),
            Block.box(3, 10, 0, 13, 16, 16));

    public SteelAnvilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? X : Z;
    }
}
