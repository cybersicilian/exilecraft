package com.cybersicilian.exile_core.fishing.trap;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A box trap ({@link Traps}): a slatted box propped on a stick. Use bait on it ({@link Traps#BOX_BAIT}) to set it. A
 * sprung trap holds its critter alive: an empty net takes it as a netted critter, an empty hand lets it go, and so
 * does breaking the trap.
 */
public final class BoxTrapBlock extends BaseEntityBlock {
    public static final MapCodec<BoxTrapBlock> CODEC = simpleCodec(BoxTrapBlock::new);
    public static final BooleanProperty BAITED = BooleanProperty.create("baited");
    /** The box is down on a critter. */
    public static final BooleanProperty SPRUNG = BooleanProperty.create("sprung");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 9, 14);

    public BoxTrapBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(BAITED, false).setValue(SPRUNG, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(BAITED, SPRUNG); }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, net.minecraft.world.level.LevelAccessor level,
            BlockPos pos, BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    /** An open trap is walked into; a sprung one is a box. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(SPRUNG) ? SHAPE : net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BoxTrapBlockEntity(pos, state); }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Traps.BOX_TRAP_BE.get(), BoxTrapBlockEntity::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BoxTrapBlockEntity trap)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean net = held.is(CritterNet.NETS) && trap.holds();
        if (!net && !held.is(Traps.BOX_BAIT)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.FAIL;
        if (net) {
            ItemStack full = trap.intoNet(held);
            if (full.isEmpty()) return ItemInteractionResult.FAIL;
            held.shrink(1);
            if (held.isEmpty()) player.setItemInHand(hand, full);
            else player.getInventory().placeItemBackInInventory(full);
        } else if (!trap.bait(held)) {
            Cue.no(sp, pos, Why.FULL);   // already baited, or a critter is in it
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BoxTrapBlockEntity trap) {
            if (!trap.release(sl)) {
                ItemStack bait = trap.takeBait();
                if (!bait.isEmpty()) player.getInventory().placeItemBackInInventory(bait);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BoxTrapBlockEntity trap) {
            trap.release(sl);
            ItemStack bait = trap.takeBait();
            if (!bait.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, bait);
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
