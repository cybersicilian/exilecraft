package com.cybersicilian.exile_frontier.boss.anu;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the forty-two Assessors (docs/bosses/27-anu.md § Summon and arena, § Phase 3; #3099): a seated judge of
 * blackstone on a plinth by the Weighing Hall's wall, facing the floor. They watch and do not fight. In the Last
 * Weighing their eyes light one after another round the hall ({@link AnuHall#light}); the count of lit eyes is the
 * tell, and when the last lights the weighing is over. Nothing else sets {@link #LIT}.
 */
public class AssessorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<AssessorBlock> CODEC = simpleCodec(AssessorBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 16.0, 13.0);

    public AssessorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Lit eyes give the soul's light; a dark Assessor gives none. */
    public static int light(BlockState state) {
        return state.getValue(LIT) ? 10 : 0;
    }
}
