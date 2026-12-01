package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pelt rug laid on the floor, head toward {@link #FACING}. Its species lives on {@link PeltRugBlockEntity} as
 * {@link HuntTrophies#TROPHY}; {@link #PATTERN} picks the drawing (the big five's own, or the tinted one).
 */
public final class PeltRugBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<PeltRugBlock> CODEC = simpleCodec(PeltRugBlock::new);
    public static final EnumProperty<RugPattern> PATTERN = EnumProperty.create("pattern", RugPattern.class);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public PeltRugBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PATTERN, RugPattern.TINTED));
    }

    @Override
    protected MapCodec<PeltRugBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PATTERN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        RugPattern pattern = HuntTrophies.species(ctx.getItemInHand()).map(Pelts::patternOf).orElse(RugPattern.TINTED);
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()).setValue(PATTERN, pattern);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** As a carpet: anything below holds it up. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.isEmptyBlock(pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PeltRugBlockEntity(pos, state);
    }

    /** Pick-block gives this species' rug, not a blank one. */
    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = super.getCloneItemStack(state, target, level, pos, player);
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) stack.applyComponents(be.collectComponents());
        return stack;
    }
}
