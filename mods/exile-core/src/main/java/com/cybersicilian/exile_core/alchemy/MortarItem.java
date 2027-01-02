package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The mortar and pestle (Alchemy tab, the rig): hold it in the main hand and an ingredient in the other; each use
 * grinds the ingredient finer, which lengthens its path on the cauldron map. The grind is stored on the stack.
 */
public class MortarItem extends Item {
    private static final int COOLDOWN_TICKS = 8;

    public MortarItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack mortar = player.getItemInHand(hand);
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack ing = player.getItemInHand(other);
        // its how-to card, the first time it is used at all (an empty other hand included): #1885
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_core:mortar", mortar);
        }
        // black powder (#986): sneak to load saltpeter, sulphur or charcoal into the bowl; an empty hand grinds the bowl
        if (com.cybersicilian.exile_core.explosive.BlackPowder.takes(player, mortar, ing)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.cybersicilian.exile_core.explosive.BlackPowder.use(sp, mortar, ing);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            return InteractionResultHolder.sidedSuccess(mortar, level.isClientSide());
        }
        if (ing.isEmpty()) return InteractionResultHolder.pass(mortar);
        if (!level.isClientSide()) {
            if (AlchemyTables.ingredientFor(ing) == null) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, Why.WRONG_TOOL);
                return InteractionResultHolder.fail(mortar);
            }
            float before = grind(ing);
            float after = (float) AlchemyIngredient.grindOnce(before, AlchemyEffects.CFG);
            ing.set(AlchemyRegistry.GRIND.get(), after);
            Beats.beat(player, WorkBeat.GRIND, "apothecary");
            level.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.5f, 1.4f);
            // how fine it is now: the dial at your hands, the ingredient in its face (exact grind is on the tooltip)
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.glance(sp, Cue.hands(sp), Cue.Gauge.PROGRESS, after, ing);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        return InteractionResultHolder.sidedSuccess(mortar, level.isClientSide());
    }

    public static float grind(ItemStack stack) {
        Float g = stack.get(AlchemyRegistry.GRIND.get());
        return g == null ? 0f : g;
    }

    /** Shown on any ground ingredient (registered as a tooltip listener, since the ingredients are other mods' items). */
    public static void groundTooltip(ItemStack stack, List<Component> lines) {
        Float g = stack.get(AlchemyRegistry.GRIND.get());
        if (g != null) lines.add(Component.translatable("exile_core.alchemy.ground", Math.round(g * 100)).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("exile_core.alchemy.mortar_hint").withStyle(ChatFormatting.GRAY));
    }
}
