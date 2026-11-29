package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.automata.Automaton;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * A glass vial with electrum contacts that holds up to {@link Automaton#CAPACITY} R. Hold use to wind it from your own
 * mana bar ({@link ManaSource}); from Act 3 a mana pool fills an empty one (a Botania infusion recipe). Use it on a
 * golem to slot it into the golem's back ({@link CellSlot}).
 */
public final class ResonanceCell extends Item {
    /** Ticks of holding use to wind a cell. */
    public static final int WIND_TICKS = 32;
    private static final int BAR = 0x3F7FB8; // the Ledger's Resonance blue

    public ResonanceCell(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (Automata.charge(s) >= Automaton.CAPACITY) return InteractionResultHolder.pass(s);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return WIND_TICKS; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer p) {
            int have = Automata.charge(stack);
            int moved = ManaSource.active().draw(p, Automaton.CAPACITY - have);
            if (moved > 0) {
                Automata.setCharge(stack, have + moved);
                level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.2f);
                p.displayClientMessage(Component.translatable("exile_core.automata.wound", moved, have + moved), true);
            } else {
                p.displayClientMessage(Component.translatable(ManaSource.active() == ManaSource.NONE
                        ? "exile_core.automata.no_mana_source" : "exile_core.automata.no_mana"), true);
            }
        }
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return true; }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Mth.clamp(Math.round(13f * Automata.charge(stack) / Automaton.CAPACITY), 0, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) { return BAR; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        int r = Automata.charge(stack);
        lines.add(Component.translatable("exile_core.automata.charge", r, Automaton.CAPACITY, Automaton.minutesLeft(r))
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("exile_core.automata.cell_hint").withStyle(ChatFormatting.GRAY));
    }
}
