package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The bound chest (docs/invasions-and-defense.md, the strongbox; #556, #1907): an iron-banded store with a hasp, one row
 * of nine, that raiding thieves pass by (it is in {@code #exile_legends:strongboxes}). Iron is the infrastructure metal,
 * so it is banded, not steel. It faces whoever set it down; it opens as any store does. Named so, not "strongbox", since
 * the Plundering perk has that name (docs/plans/tower-defence-deepening.md, call 4). Its bands show its grade
 * ({@link GradedBoxBlock#GRADE}, #3441).
 */
public final class BoundChestBlock extends GradedBoxBlock {
    public static final MapCodec<BoundChestBlock> CODEC = simpleCodec(BoundChestBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 13, 15);

    public BoundChestBlock(Properties props) {
        super(1, 9, props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(GRADE, StorageGrade.DEFAULT.ordinal()));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return super.getStateForPlacement(ctx).setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    /**
     * No mob paths through it, as through no vanilla chest. Its shape is not a full block, which the default reads as
     * open ground, and the walker takes a cell's floor from the block under it: a path ran straight through the chest
     * at floor height, so a mob walked into its 13-pixel side (higher than a step) and never jumped or went round.
     * A raiding thief bound for the crate beyond it stood against it for good (Legends' aThiefPassesABoundChestBy).
     */
    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) { return false; }
}
