package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Hundredcar's crown on a wall (docs/bosses/30-hundredcar.md § Drops; #3459): the trophy, hung by its hub on the
 * side of a block, its six petals as they were at the kill. Each petal is a state ({@link #PETALS}: whole or struck
 * off); the head stamps them on the crown it drops ({@link #stamp}, the item's block-state component), setting it on
 * a wall keeps them, and breaking it gives the same crown back (its loot table copies the state). It needs the wall
 * behind it and pops off when that goes.
 */
public class HundredcarCrownBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<HundredcarCrownBlock> CODEC = simpleCodec(HundredcarCrownBlock::new);
    /** Petal {@code i} is whole: clockwise from the top as the crown faces you. */
    public static final BooleanProperty[] PETALS = new BooleanProperty[HundredcarRig.PETALS];

    static {
        for (int i = 0; i < PETALS.length; i++) PETALS[i] = BooleanProperty.create("petal_" + i);
    }

    private static final VoxelShape NORTH = Block.box(0.0, 0.0, 13.0, 16.0, 16.0, 16.0),
            SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 3.0),
            WEST = Block.box(13.0, 0.0, 0.0, 16.0, 16.0, 16.0),
            EAST = Block.box(0.0, 0.0, 0.0, 3.0, 16.0, 16.0);

    public HundredcarCrownBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH);
        for (BooleanProperty petal : PETALS) state = state.setValue(petal, true);
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        // PETALS is filled by the static block above, which runs before any instance is made.
        for (BooleanProperty petal : PETALS) builder.add(petal);
    }

    /** Marks {@code crown} with which petals are whole, so the block it is set down as shows them. */
    public static void stamp(ItemStack crown, boolean[] whole) {
        BlockItemStateProperties state = BlockItemStateProperties.EMPTY;
        for (int i = 0; i < PETALS.length && i < whole.length; i++) state = state.with(PETALS[i], whole[i]);
        crown.set(DataComponents.BLOCK_STATE, state);
    }

    /** How many petals of {@code state} are whole. */
    public static int whole(BlockState state) {
        int n = 0;
        for (BooleanProperty petal : PETALS) if (state.getValue(petal)) n++;
        return n;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    /** It hangs on the block behind it. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    /** Set on the side of a block it faces out from; on a floor or ceiling, on whichever wall beside it will hold it. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction look : context.getNearestLookingDirections()) {
            if (look.getAxis().isVertical()) continue;
            BlockState state = defaultBlockState().setValue(FACING, look.getOpposite());
            if (state.canSurvive(context.getLevel(), context.getClickedPos())) return state;
        }
        return null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState() : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
