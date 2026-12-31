package com.cybersicilian.exile_core.food.larder;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * The larder (docs/food-systems.md § The slice, #706): a curing frame with four bone hooks. Use a salted raw cut or a
 * cheese wheel (#2362) on it to hang it; use it with an empty hand to take down the most-cured cut. The cure itself is
 * {@link CuringRack}'s, kept by {@link LarderBlockEntity}.
 * Anything else in hand passes through (a block still places against it).
 */
public final class LarderBlock extends FacingEntityBlock {
    public static final MapCodec<LarderBlock> CODEC = simpleCodec(LarderBlock::new);

    public LarderBlock(Properties props) {
        super(Shapes.or(box(0, 0, 4, 2, 16, 12), box(14, 0, 4, 16, 16, 12), box(2, 13, 6, 14, 15, 10)), props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new LarderBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ExileFood.LARDER_BE.get(), LarderBlockEntity::serverTick);
    }

    /** A cured cut glints where it hangs. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof LarderBlockEntity larder)) return;
        int i = random.nextInt(larder.rack().size());
        if (larder.rack().cure(i) < 1) return;
        Direction along = state.getValue(FACING).getClockWise();
        double at = (i + 1) * 0.2 - 0.5;   // the hooks stand a fifth of the frame apart (LarderRenderer)
        Waits.ready(level, pos.getX() + 0.5 + along.getStepX() * at, pos.getY() + 0.5, pos.getZ() + 0.5 + along.getStepZ() * at, 0.08, random);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        // Only an empty hand reaches useWithoutItem. An unrelated block may still be placed against the rack.
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!CuringRack.hangable(held)) {
            // an unsalted or already-cured cut is told why (#2549); anything else passes on
            if (!CuringRack.refused(held)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if (player instanceof ServerPlayer sp) CuringRack.refuse(sp, pos, held);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof LarderBlockEntity larder) || !larder.hang(held,player instanceof ServerPlayer server ? server : null)) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.FULL);   // every hook full: the knock
            return ItemInteractionResult.CONSUME;
        }
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof LarderBlockEntity larder) {
            ItemStack cut = larder.takeDown(sp);
            if (cut.isEmpty()) return InteractionResult.PASS;
            if (!player.getInventory().add(cut)) player.drop(cut, false);
            level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.1f);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LarderBlockEntity larder) {
            for (ItemStack cut : larder.release()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), cut);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
