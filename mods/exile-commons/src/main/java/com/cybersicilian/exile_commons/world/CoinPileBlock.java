package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pile of money beads set down on a block: the placed form of a bead, taken over from Create Deco's coin stacks so
 * the pack has one pile per kind (Ian, 2026-11-29). Each layer is one bead, up to eight. Using a bead on a block sets
 * one down; using it on a pile of the same gem adds a layer (sneak: as many as fit). Breaking it gives the beads
 * back, which go into the purse when picked up. A pile glows softly, more as it grows (Ian, 2026-12-01: money as
 * gems, "thinking like Stormlight Archive"): light 2 for one bead up to 6 for eight, below a torch's 14.
 */
public class CoinPileBlock extends Block {
    public static final int MAX = 8;
    public static final IntegerProperty COINS = BlockStateProperties.LAYERS;
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX + 1];

    static {
        for (int i = 1; i <= MAX; i++) SHAPES[i] = Block.box(3, 0, 3, 13, i * 1.5, 13);
    }

    public final Coins.Kind kind;

    /** The pile's light: 2 for one bead, up to 6 for a full pile. */
    public static int light(BlockState state) {
        return 2 + state.getValue(COINS) / 2;
    }

    public CoinPileBlock(Coins.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(COINS, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COINS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(COINS)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new net.minecraft.world.item.ItemStack(com.cybersicilian.exile_commons.registry.CommonsRegistries.coin(kind));
    }
}
