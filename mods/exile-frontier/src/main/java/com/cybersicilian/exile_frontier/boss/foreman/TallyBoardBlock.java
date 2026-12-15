package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.Vec3;

/**
 * The tally board (docs/bosses/14-crane-foreman.md § Summon and arena, #3000): the order's chalked board at the foot of
 * the Raising Yard's west wall. A work order hung on it calls the Foreman out to the middle of the yard, and the fight
 * is the yard's ({@link ForemanYard#build}): its rim, its rails, its bay. It faces the yard, and that facing is how the
 * yard reads which way it was turned when it was placed. Any other hand is shown the work order.
 */
public class TallyBoardBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TallyBoardBlock> CODEC = simpleCodec(TallyBoardBlock::new);
    private static final double ALONE = 128.0;

    public TallyBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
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

    /** The middle of the yard whose board stands at {@code board}, facing {@code facing}: where the Foreman comes to. */
    static Vec3 middle(BlockPos board, Direction facing) {
        return Vec3.atBottomCenterOf(board.relative(facing, ForemanYard.BOARD));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (!stack.is(ForemanRegistry.WORK_ORDER.get())) {
            if (sp != null) Cue.want(sp, pos, new ItemStack(ForemanRegistry.WORK_ORDER.get())); // the board wants its order
            return ItemInteractionResult.FAIL;
        }
        Direction facing = state.getValue(FACING);
        boolean taken = !server.getEntitiesOfClass(CraneForemanEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty();
        if (taken || WorkOrderItem.callAt(server, player, middle(pos, facing), facing) == null) {
            if (sp != null) {
                sp.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        return ItemInteractionResult.CONSUME;
    }
}
