package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The Stellar Cannon's frame (#1962): the three war engines' cores caged in tungsten, the gun's firing seat. Placed on
 * the crown (anywhere inside the Stellar Cannon) it is seated, which earns the Act 10 node. Use the Starlit Lens on it
 * to set the lens; use it with an empty hand to fire ({@link CannonShot}), or to hear what is still missing.
 * Breaking it gives the lens back.
 */
public class CannonFrameBlock extends Block {
    /** Whether the Starlit Lens is set in it. */
    public static final BooleanProperty LENS = BooleanProperty.create("lens");
    /** Hint subject for a frame seated on the crown, under {@link CannonChargers#HINT}. */
    public static final String SEATED = "frame";

    public CannonFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LENS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LENS);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            if (CannonChargers.inCannon(server, pos)) {
                Cue.done(server, pos);
                ExileHints.fire(player, CannonChargers.HINT, SEATED);
            } else {
                Cue.no(player, pos, Why.PLACE);
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!isLens(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (state.getValue(LENS)) {
            return ItemInteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            level.setBlockAndUpdate(pos, state.setValue(LENS, true));
            stack.consume(1, player);
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.7F);
            Cue.done(server, pos);
            if (CannonChargers.inCannon(server, pos)) {
                ExileHints.fire(sp, CannonChargers.HINT, "lens");
                com.cybersicilian.exile_core.progress.WorkEvidence.nearby(server, pos, "crown_lens");
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (state.getValue(LENS) && CannonChargers.inCannon(server, pos))
                com.cybersicilian.exile_core.progress.WorkEvidence.nearby(server, pos, "crown_lens");
            CannonShot.tryFire(server, pos, state.getValue(LENS), sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && state.getValue(LENS) && !level.isClientSide) {
            BuiltInRegistries.ITEM.getOptional(CannonRegistry.STARLIT_LENS)
                    .ifPresent(lens -> Block.popResource(level, pos, new ItemStack(lens)));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    static boolean isLens(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(CannonRegistry.STARLIT_LENS);
    }
}
