package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The pack's barrel (#3437, docs/plans/graded-storage-and-hearths.md § 2): {@code <wood>_barrel} for every wood, in
 * place of {@code minecraft:barrel}. Cooper's work at the carpentry bench, Act 1. Its verb is <b>bulk of one kind</b>:
 * it holds a single kind of item (a barrel of arrows, flour or nails, not a second chest), and so more of it than a
 * chest of its grade: Rough 11 slots to Masterwork 19. Its hoops show the grade ({@link PackChestBlock#GRADE}).
 */
public class PackBarrelBlock extends StorageBoxBlock {
    public static final MapCodec<PackBarrelBlock> CODEC = simpleCodec(PackBarrelBlock::new);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);
    /** Plain size: Rough 11, two more a grade. */
    public static final int PLAIN_SLOTS = 13;

    public PackBarrelBlock(Properties props) {
        super(2, PLAIN_SLOTS, false, props);
        registerDefaultState(stateDefinition.any().setValue(PackChestBlock.GRADE, StorageGrade.DEFAULT.ordinal()));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(PackChestBlock.GRADE); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(PackChestBlock.GRADE, StorageGrade.of(ctx.getItemInHand()).ordinal());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
}
