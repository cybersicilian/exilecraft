package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The pack's chest (#3437, docs/plans/graded-storage-and-hearths.md § 2; Ian, 2026-12-12: "Chests should have a
 * model"): {@code <wood>_chest} for every wood, in place of {@code minecraft:chest}. Act 1 at the carpentry bench.
 * Items only, as every store; graded (#3436): Rough 9 slots to Masterwork 17, and its fittings show its grade
 * ({@link #GRADE}: cordage lashing, pegged, copper corners, iron bands, brass fittings). Its lid is a moving part that
 * stays up while someone is within reach (part/client CoreWorks).
 *
 * <p><b>Rigged</b> (in place of the trapped chest): a tripwire hook sneak-used on it rigs it, and opening it then sends
 * a short signal. One chest, one more verb, no second block.
 */
public class PackChestBlock extends GradedBoxBlock {
    public static final MapCodec<PackChestBlock> CODEC = simpleCodec(PackChestBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** A rigged chest's signal, while it was just opened. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape BED = box(1, 0, 1, 15, ChestLayout.BED, 15);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 14, 15);
    /** Plain size: Rough 9, two more a grade. */
    public static final int PLAIN_SLOTS = 11;
    private static final int PULSE = 15;

    public PackChestBlock(Properties props) {
        super(2, PLAIN_SLOTS, props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(GRADE, StorageGrade.DEFAULT.ordinal()).setValue(POWERED, false).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FACING, POWERED, OPEN);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return state.getValue(OPEN) ? BED : SHAPE; }

    /** Sneak-use a hook to rig. Take from the open bed, deposit through the sides or shut lid. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.is(Items.TRIPWIRE_HOOK) && player.isShiftKeyDown()
                && level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box && !box.rigged()) {
            if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
            box.rig();
            held.consume(1, player);
            level.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 1f, 1f);
            return ItemInteractionResult.CONSUME;
        }
        // Taking the first piece can fill the selected hand. Keep the next click on the same pile a take.
        if (!held.isEmpty() && state.getValue(OPEN) && level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
            int slot = new ChestLayout(box.openSlots()).slot(state, hit);
            if (slot >= 0) {
                // Consume repeats on the emptied place so holding use cannot put the stack right back.
                if (!box.getItem(slot).isEmpty() && player instanceof ServerPlayer sp && !sp.isSpectator())
                    BoxTray.withdraw(sp, box, slot, player.isShiftKeyDown());
                return level.isClientSide() ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
            }
        }
        return super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || sp.isSpectator()
                || !(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box)) return InteractionResult.PASS;
        if (state.getValue(OPEN)) {
            int slot = new ChestLayout(box.openSlots()).slot(state, hit);
            if (slot >= 0) BoxTray.withdraw(sp, box, slot, player.isShiftKeyDown());
            else close(level, pos, state);
            return InteractionResult.CONSUME;
        }

        BoxTray.returnOverflow(sp, box);
        boolean trip = box.rigged() && !state.getValue(POWERED);
        BlockState opened = state.setValue(OPEN, true);
        level.setBlock(pos, trip ? opened.setValue(POWERED, true) : opened, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.6f, 1f);
        if (trip) {
            level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 1f);
            level.updateNeighborsAt(pos.below(), this);
        }
        level.scheduleTick(pos, this, PULSE);
        return InteractionResult.CONSUME;
    }

    private void close(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.6f, 1f);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED)) {
            state = state.setValue(POWERED, false);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos.below(), this);
        }
        if (!state.getValue(OPEN)) return;
        if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4.5, false) == null)
            close(level, pos, state);
        else level.scheduleTick(pos, this, PULSE);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return state.getValue(POWERED) ? 15 : 0; }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return side == Direction.UP && state.getValue(POWERED) ? 15 : 0;
    }
}
