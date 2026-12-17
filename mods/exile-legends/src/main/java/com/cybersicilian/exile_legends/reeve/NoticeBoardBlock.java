package com.cybersicilian.exile_legends.reeve;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The town's Notice Board, three blocks wide and three high (Ian, 2026-12-16: "It should also be a bigger block, I think
 * - like 3 wide and 3 high"): a cork board between two spruce posts under a little roof, the town's sheets pinned on the
 * side it {@link #FACING faces}. Point at a sheet to read it, use it to take it on or hand in what it asks
 * ({@link NoticeBoard}, {@code client/NoticeBoardRenderer}); use the bare cork with goods in hand to give them to the
 * first ask that wants them.
 *
 * <p>Nine cells ({@link BoardPart}) make one board: any of them broken takes it all down for one item. Set down where
 * there is no room it stands as a small board one block across, and so do the boards of worlds older than this; a small
 * one grows to its full size once it has room ({@link #grow}).
 */
public class NoticeBoardBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<BoardPart> PART = EnumProperty.create("part", BoardPart.class);
    private static final VoxelShape SMALL_Z = Shapes.or(Block.box(0, 0, 7, 16, 15, 9), Block.box(-1, 15, 5.5, 17, 17, 10.5));
    private static final VoxelShape SMALL_X = Shapes.or(Block.box(7, 0, 0, 9, 15, 16), Block.box(5.5, 15, -1, 10.5, 17, 17));
    private static final VoxelShape PANEL_Z = Block.box(0, 0, 6.5, 16, 16, 9.5), PANEL_X = Block.box(6.5, 0, 0, 9.5, 16, 16);
    /** How far up a bottom cell the board's lower edge hangs, in pixels. */
    private static final int HANGS = 10;
    /** Sets one cell of a board: told to clients, with no drops and no neighbours asked while the board is half there. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    public NoticeBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BoardPart.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** Set down by a player or by a town ({@code TownFixtures}): at its full size where there is room. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) grow(level, pos, state);
    }

    /** A small board opens to its full size about its foot when every cell it needs is free; false when it stays small. */
    static boolean grow(Level level, BlockPos foot, BlockState state) {
        if (state.getValue(PART) != BoardPart.SINGLE) return false;
        Direction facing = state.getValue(FACING);
        for (BoardPart p : BoardPart.values()) {
            if (!p.big()) continue;
            BlockPos at = p.at(foot, facing);
            if (!level.isInWorldBounds(at) || !level.isLoaded(at)) return false;
            if (p != BoardPart.BOTTOM) {
                BlockState there = level.getBlockState(at);
                if (!there.canBeReplaced() || !there.getFluidState().isEmpty()) return false;
            }
            if (p.up == 0 && p.right != 0 && !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return false;
            // never across a doorway
            if (level.getBlockState(at.relative(facing)).getBlock() instanceof DoorBlock
                    || level.getBlockState(at.relative(facing.getOpposite())).getBlock() instanceof DoorBlock) return false;
        }
        for (BoardPart p : BoardPart.values()) {
            if (p.big()) level.setBlock(p.at(foot, facing), state.setValue(PART, p), QUIET);
        }
        return true;
    }

    /** One cell gone, the rest of the board goes with it; the cell broken has dropped the board. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        BoardPart part = state.getValue(PART);
        if (next.is(this) || !part.big()) return;
        Direction facing = state.getValue(FACING);
        BlockPos foot = part.foot(pos, facing);
        for (BoardPart p : BoardPart.values()) {
            if (!p.big() || p == part) continue;
            BlockPos at = p.at(foot, facing);
            BlockState there = level.getBlockState(at);
            if (there.is(this) && there.getValue(PART) == p && there.getValue(FACING) == facing) {
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    /** Boards of older worlds and of structures have no block entity until somebody asks for it, so they look round now and then. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) == BoardPart.SINGLE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.getBlockEntity(pos);
        grow(level, pos, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        return state.rotate(mirror.getRotation(state.getValue(FACING))).setValue(PART, state.getValue(PART).mirrored());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean z = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        BoardPart part = state.getValue(PART);
        if (!part.big()) return z ? SMALL_Z : SMALL_X;
        if (part.up > 0) return z ? PANEL_Z : PANEL_X;
        return BOTTOM[z ? 0 : 1][part.right == 0 ? 1 : world(state.getValue(FACING), part.right) < 0 ? 0 : 2];
    }

    /** Which way along the world's axis the reader's {@code right} lies. */
    private static int world(Direction facing, int right) {
        Direction d = facing.getCounterClockWise();
        return (d.getStepX() + d.getStepZ()) * right;
    }

    /** The bottom row's shapes, by axis then by side of the world (low, middle, high): the board's lower edge, and the outer cells' posts. */
    private static final VoxelShape[][] BOTTOM = {
            {Shapes.or(Block.box(0, HANGS, 6.5, 16, 16, 9.5), Block.box(0, 0, 6, 4, HANGS, 10)),
                    Block.box(0, HANGS, 6.5, 16, 16, 9.5),
                    Shapes.or(Block.box(0, HANGS, 6.5, 16, 16, 9.5), Block.box(12, 0, 6, 16, HANGS, 10))},
            {Shapes.or(Block.box(6.5, HANGS, 0, 9.5, 16, 16), Block.box(6, 0, 0, 10, HANGS, 4)),
                    Block.box(6.5, HANGS, 0, 9.5, 16, 16),
                    Shapes.or(Block.box(6.5, HANGS, 0, 9.5, 16, 16), Block.box(6, 0, 12, 10, HANGS, 16))}};

    /** The board's foot, for any of its cells. */
    public static BlockPos foot(BlockState state, BlockPos pos) {
        return state.getValue(PART).foot(pos, state.getValue(FACING));
    }

    /** With goods in hand the board is still used: what is pointed at decides ({@link #useWithoutItem}). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** The reader's own screen knows which sheet they point at, so it asks the server for it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) com.cybersicilian.exile_legends.reeve.client.NoticeClient.use(foot(state, pos), player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART).foot() ? new NoticeBoardBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ReeveInit.NOTICE_BOARD_ENTITY.get() ? null
                : (BlockEntityTicker<T>) (BlockEntityTicker<NoticeBoardBlockEntity>) NoticeBoardBlockEntity::tick;
    }
}
