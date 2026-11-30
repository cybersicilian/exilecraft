package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import java.util.Optional;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Forgery;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.network.chat.Component;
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
 * A coin. Coins live in the player's purse (Exile Core's {@code Purse}); one in the hand is one you took out to use.
 * Use it on a block to set down a coin pile (or add to a pile of the same metal; sneak: as many as fit), use it on a
 * Town Ledger to deposit the stack into your account there (which pays your Outpost Deeds' upkeep), or sneak-use it
 * in the air to put the stack back in the purse. A full stack of 100 turns into one coin of the next kind on its own.
 * Forged coins ({@link Forgery}) do none of that: the purse refuses them and they make no piles; the one way to spend
 * them is to pass them at a Town Ledger, where the town may catch them.
 */
public class CoinItem extends Item {
    public final Coins.Kind kind;

    public CoinItem(Coins.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || kind == Coins.Kind.DIAMOND || CommonsRegistries.forged(stack)
                || !(entity instanceof Player player)) {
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
        if (!player.isShiftKeyDown() || CommonsRegistries.forged(stack)) {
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
            if (level instanceof ServerLevel server && player != null) deposit(server, player, pos, stack);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (CommonsRegistries.forged(stack)) return InteractionResult.PASS; // a pile would forget it was forged
        boolean all = player != null && player.isShiftKeyDown();
        CoinPileBlock pile = CommonsRegistries.pile(kind);
        if (at.is(pile) && at.getValue(CoinPileBlock.COINS) < CoinPileBlock.MAX) {
            int have = at.getValue(CoinPileBlock.COINS);
            int add = all ? Math.min(stack.getCount(), CoinPileBlock.MAX - have) : 1;
            if (!level.isClientSide) {
                level.setBlock(pos, at.setValue(CoinPileBlock.COINS, have + add), Block.UPDATE_ALL);
                stack.shrink(add);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6F, 1.6F);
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
            level.playSound(null, place, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void deposit(ServerLevel server, Player player, BlockPos pos, ItemStack stack) {
        SettlementData data = SettlementData.get(server.getServer());
        Optional<SettlementData.Town> town = data.townAt(server, pos);
        if (town.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos);
            return;
        }
        long value = kind.value * stack.getCount();
        if (CommonsRegistries.forged(stack) && player instanceof ServerPlayer sp) {
            pass(server, sp, pos, stack, data, town.get(), value);
            return;
        }
        data.deposit(town.get(), player.getUUID(), value);
        stack.setCount(0);
        // into the town chest: a clink of coin (the balance is the town ledger's to show)
        server.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.6f);
    }

    /**
     * Passes forged coin at a Ledger: the town either takes it as real (it joins the account, and the money supply)
     * or catches it, destroys it and remembers who brought it.
     */
    private void pass(ServerLevel server, ServerPlayer player, BlockPos pos, ItemStack stack, SettlementData data,
                      SettlementData.Town town, long value) {
        int quality = stack.getOrDefault(CommonsRegistries.FORGED.get(), 0);
        int trade = ExileSkills.level(player, Skill.TRADE);
        double chance = Forgery.catchChance(EconomyData.forgery(), quality, trade, stack.getCount());
        stack.setCount(0);
        if (server.random.nextDouble() < chance) {
            data.economy().forgeryCaught(value);
            town.settlement.people.forEach(p -> p.feel(player.getUUID(), Relationship.Event.COUNTERFEIT));
            Cue.no(player, pos);   // caught: the coin is gone and the townsfolk remember (no chat line, docs/feedback.md)
            // the nearest townsperson cries it out
            TownspersonEntity witness = server.getNearestEntity(TownspersonEntity.class,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat(), player,
                    pos.getX(), pos.getY(), pos.getZ(), new net.minecraft.world.phys.AABB(pos).inflate(16));
            if (witness != null) {
                Cue.say(witness, Component.translatable("message.exile_commons.forgery.caught", town.settlement.name));
            }
            server.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4f, 1.8f);
        } else {
            data.deposit(town, player.getUUID(), value);
            data.economy().forgeryPassed(value);
            server.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.6f);
        }
        data.setDirty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        Integer quality = stack.get(CommonsRegistries.FORGED.get());
        if (quality != null) tooltip.add(Component.translatable("item.exile_commons.coin.forged", quality)
                .withStyle(net.minecraft.ChatFormatting.DARK_RED));
    }
}
