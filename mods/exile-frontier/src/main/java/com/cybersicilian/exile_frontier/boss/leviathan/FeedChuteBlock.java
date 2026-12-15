package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Stall's feed chute (docs/bosses/13-sapper-leviathan.md § Summon and arena, #2999): the hatch in the west wall,
 * under the handlers' gallery, that the worm was fed through. A gorging cask rolled into it tumbles into the yard and
 * wakes the Leviathan at its anchor's end. It faces the yard, and that facing is how {@link LeviathanStall} reads which
 * way the hangar was turned when it was placed. An empty hand (or any other thing) is shown the cask it wants.
 */
public class FeedChuteBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FeedChuteBlock> CODEC = simpleCodec(FeedChuteBlock::new);
    /** No second worm within this many blocks of the chute. */
    private static final double ALONE = 128.0;

    public FeedChuteBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (!stack.is(LeviathanRegistry.GORGING_CASK.get())) {
            if (sp != null) Cue.want(sp, pos, new ItemStack(LeviathanRegistry.GORGING_CASK.get())); // the chute wants its cask
            return ItemInteractionResult.FAIL;
        }
        LeviathanStall stall = LeviathanStall.at(server, pos);
        boolean taken = !server.getEntitiesOfClass(SapperLeviathanEntity.class,
                player.getBoundingBox().inflate(ALONE)).isEmpty();
        if (stall == null || taken || GorgingCaskItem.callAt(server, player, stall) == null) {
            if (sp != null) {
                sp.playNotifySound(SoundEvents.MUD_STEP, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        server.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 1.5F, 0.5F);
        return ItemInteractionResult.CONSUME;
    }
}
