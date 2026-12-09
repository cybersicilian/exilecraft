package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A money bead: a cut gem sealed in glass, the pack's money (Ian, 2026-12-01; the code calls money "coins").
 * Beads live in the player's purse (Exile Core's {@code Purse}); one in the hand is one you took out to use.
 * Use it on a block to set down a bead pile (or add to a pile of the same gem; sneak: as many as fit), use it on a
 * Town Ledger to deposit the stack into your account there (which pays your Outpost Deeds' upkeep), or sneak-use it
 * in the air to put the stack back in the purse. A full stack of 100 turns into one bead of the next kind on its own.
 * No recipe, press or die makes a bead, and no mined gem is money (README rule: coins can't be made, #1359).
 */
public class CoinItem extends Item {
    public final Coins.Kind kind;

    public CoinItem(Coins.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || kind == Coins.Kind.DIAMOND || !(entity instanceof Player player)) {
            return;
        }
        if (stack.getCount() >= 100) {
            stack.shrink(100);
            ItemStack up = new ItemStack(CommonsRegistries.coin(Coins.Kind.values()[kind.ordinal() + 1]));
            if (!player.getInventory().add(up)) {
                player.drop(up, false);
            }
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer sp) {
            com.cybersicilian.exile_core.purse.Purse.add(sp, kind.value * stack.getCount());
            stack.setCount(0);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        BlockPos pos = ctx.getClickedPos();
        BlockState at = level.getBlockState(pos);
        if (at.getBlock() instanceof TownLedgerBlock) {
            if (level instanceof ServerLevel server && player != null) {
                deposit(server, player, pos, stack);
                TownLedgerBlock.move(level, pos, TownLedgerBlock.DRAWER);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean all = player != null && player.isShiftKeyDown();
        CoinPileBlock pile = CommonsRegistries.pile(kind);
        if (at.is(pile) && at.getValue(CoinPileBlock.COINS) < CoinPileBlock.MAX) {
            int have = at.getValue(CoinPileBlock.COINS);
            int add = all ? Math.min(stack.getCount(), CoinPileBlock.MAX - have) : 1;
            if (!level.isClientSide) {
                level.setBlock(pos, at.setValue(CoinPileBlock.COINS, have + add), Block.UPDATE_ALL);
                stack.shrink(add);
                level.playSound(null, pos, SoundEvents.SMALL_AMETHYST_BUD_PLACE, SoundSource.BLOCKS, 0.6F, 1.6F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        BlockPos place = at.canBeReplaced() ? pos : pos.relative(ctx.getClickedFace());
        BlockState there = level.getBlockState(place);
        BlockState state = pile.defaultBlockState();
        if (!there.canBeReplaced() || !state.canSurvive(level, place)
                || (player != null && !level.mayInteract(player, place))) {
            return InteractionResult.PASS;
        }
        int add = all ? Math.min(stack.getCount(), CoinPileBlock.MAX) : 1;
        if (!level.isClientSide) {
            level.setBlock(place, state.setValue(CoinPileBlock.COINS, add), Block.UPDATE_ALL);
            stack.shrink(add);
            level.playSound(null, place, SoundEvents.SMALL_AMETHYST_BUD_PLACE, SoundSource.BLOCKS, 0.6F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void deposit(ServerLevel server, Player player, BlockPos pos, ItemStack stack) {
        SettlementData data = SettlementData.get(server.getServer());
        Optional<SettlementData.Town> town = data.townAt(server, pos);
        if (town.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos, Why.PLACE);
            return;
        }
        long value = kind.value * stack.getCount();
        // Sneaking, a house member pays into its house's purse here instead (docs/companies.md § The house).
        java.util.UUID account = player instanceof net.minecraft.server.level.ServerPlayer sp
                ? com.cybersicilian.exile_core.company.Fellows.purse(sp, false).orElse(Characters.id(player)) : Characters.id(player);
        data.deposit(town.get(), account, value);
        stack.setCount(0);
        // into the town chest: a clink of glass (the balance is the town ledger's to show)
        server.playSound(null, pos, net.minecraft.sounds.SoundEvents.SMALL_AMETHYST_BUD_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.6f);
    }
}
