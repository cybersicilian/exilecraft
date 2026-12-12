package com.cybersicilian.exile_wilderness.block.cavern;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Connecting stone table ({@code larvikite_table} and classical {@code marble_table}). Joins seamlessly across
 * horizontal neighbors of the same table so legs stand only at unjoined outer corners.
 */
public class CavernTableBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<CavernTableBlock> CODEC = simpleCodec(CavernTableBlock::new);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape LEG_NW = Block.box(1, 0, 1, 4, 13, 4);
    private static final VoxelShape LEG_NE = Block.box(12, 0, 1, 15, 13, 4);
    private static final VoxelShape LEG_SW = Block.box(1, 0, 12, 4, 13, 15);
    private static final VoxelShape LEG_SE = Block.box(12, 0, 12, 15, 13, 15);

    public CavernTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockGetter level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        boolean water = level.getFluidState(pos).getType() == Fluids.WATER;
        return defaultBlockState()
                .setValue(NORTH, level.getBlockState(pos.north()).is(this))
                .setValue(EAST, level.getBlockState(pos.east()).is(this))
                .setValue(SOUTH, level.getBlockState(pos.south()).is(this))
                .setValue(WEST, level.getBlockState(pos.west()).is(this))
                .setValue(WATERLOGGED, water);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return switch (dir) {
            case NORTH -> state.setValue(NORTH, neighbor.is(this));
            case EAST -> state.setValue(EAST, neighbor.is(this));
            case SOUTH -> state.setValue(SOUTH, neighbor.is(this));
            case WEST -> state.setValue(WEST, neighbor.is(this));
            default -> super.updateShape(state, dir, neighbor, level, pos, neighborPos);
        };
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = TOP;
        boolean n = state.getValue(NORTH);
        boolean e = state.getValue(EAST);
        boolean s = state.getValue(SOUTH);
        boolean w = state.getValue(WEST);
        if (!n && !w) shape = Shapes.or(shape, LEG_NW);
        if (!n && !e) shape = Shapes.or(shape, LEG_NE);
        if (!s && !w) shape = Shapes.or(shape, LEG_SW);
        if (!s && !e) shape = Shapes.or(shape, LEG_SE);
        return shape;
    }
}
