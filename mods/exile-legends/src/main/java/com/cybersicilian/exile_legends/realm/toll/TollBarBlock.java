package com.cybersicilian.exile_legends.realm.toll;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One length of a toll post's boom ({@link TollPostBlock}): a striped pole at waist height across the road, as hard
 * to step over as a fence while it is down. Up ({@code open}), it is nothing at all: the post shows the boom raised.
 * Chained ({@code shut}), the law has shut the road, and crossed planks stand under it. It drops nothing; the post
 * puts back a length knocked out when the boom next comes down.
 */
public class TollBarBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty SHUT = BooleanProperty.create("shut");
    private static final VoxelShape POLE_X = Block.box(0, 10, 6, 16, 15, 10);
    private static final VoxelShape POLE_Z = Block.box(6, 10, 0, 10, 15, 16);
    private static final VoxelShape SHUT_X = Shapes.or(POLE_X, Block.box(0, 0, 7, 16, 10, 9));
    private static final VoxelShape SHUT_Z = Shapes.or(POLE_Z, Block.box(7, 0, 0, 9, 10, 16));
    private static final VoxelShape WALL_X = Block.box(0, 0, 6, 16, 24, 10);
    private static final VoxelShape WALL_Z = Block.box(6, 0, 0, 10, 24, 16);

    public TollBarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(OPEN, false)
                .setValue(SHUT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, OPEN, SHUT);
    }

    /** A length of boom down along {@code axis}. */
    public BlockState down(Direction.Axis axis, boolean shut) {
        return defaultBlockState().setValue(AXIS, axis).setValue(SHUT, shut);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) return Shapes.empty();
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        return state.getValue(SHUT) ? (x ? SHUT_X : SHUT_Z) : (x ? POLE_X : POLE_Z);
    }

    /** Down, it stops anyone walking into it and can't be hopped, as a fence can't. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? WALL_X : WALL_Z;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    /** Walkers plan their way through a raised boom and round a lowered one. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(OPEN);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
