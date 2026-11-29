package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_commons.economy.Coins;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A town hall fixture, not a separate portable Ledger. Use it to read the town; sneak-use to withdraw your account. */
public final class TownLedgerBlock extends Block {
    public TownLedgerBlock(Properties properties) { super(properties); }

    /** A coin in hand deposits into your town account ({@link CoinItem#useOn}) instead of reading the ledger. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof CoinItem
                ? net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player.isShiftKeyDown()
                && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            withdraw(serverLevel, sp, pos);
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel) {
            SettlementData.get(serverLevel.getServer()).townAt(serverLevel, pos).ifPresentOrElse(town -> {
                var s = town.settlement;
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.read(sp, java.util.List.of(
                        Component.translatable("command.exile_commons.info.head", s.name,
                        s.tier.name().toLowerCase(java.util.Locale.ROOT), s.population(), Math.round(s.averageMood()),
                        Coins.format(s.market.treasury()), s.freeBedrooms)));
            }, () -> { if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos); });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sneak-use with an empty hand: your account at this town goes into your purse. */
    private static void withdraw(ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        SettlementData data = SettlementData.get(level.getServer());
        data.townAt(level, pos).ifPresentOrElse(town -> {
            long have = data.balance(town, player.getUUID());
            if (have <= 0) {
                Cue.no(player, pos);
                return;
            }
            town.accounts.remove(player.getUUID());
            data.setDirty();
            com.cybersicilian.exile_core.purse.Purse.add(player, have);
            player.displayClientMessage(Component.translatable("message.exile_commons.account.withdrawn",
                    Coins.format(have), town.settlement.name), true);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_STEP, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.4f);
        }, () -> Cue.no(player, pos));
    }
}
