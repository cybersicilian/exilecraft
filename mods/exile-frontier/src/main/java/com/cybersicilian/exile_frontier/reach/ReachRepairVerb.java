package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_commons.resident.verbs.Verb;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The Reach residents' gear-repair verb ({@code exile_frontier:repair_reach_gear}, #3299, #3300):
 * once rescued and lodged in town, a Reach resident (Lineman, Lens-grinder, Glassblower, Horologist) repairs the
 * player's held damaged gear in full for a copper fee paid to the town treasury.
 */
public final class ReachRepairVerb implements Verb {
    public static final String ID = "exile_frontier:repair_reach_gear";
    private static final long DEFAULT_COPPER = 150;

    public static void install() {
        Verbs.register(ID, new ReachRepairVerb());
    }

    private static long fee(Context c, ItemStack held) {
        long base = c.spec().copper() > 0 ? c.spec().copper() : DEFAULT_COPPER;
        double share = held.getMaxDamage() > 0 ? Math.max(0.25, (double) held.getDamageValue() / held.getMaxDamage()) : 1.0;
        return Math.max(1L, Verbs.price(c, Math.round(base * share)));
    }

    @Override
    public List<ItemStack> icons(Context c) {
        ItemStack held = c.holding(s -> !s.isEmpty() && s.isDamaged());
        if (held.isEmpty()) return List.of();
        return Purse.asCoins(fee(c, held));
    }

    @Override
    public Component press(Context c) {
        ItemStack held = c.holding(s -> !s.isEmpty() && s.isDamaged());
        if (held.isEmpty()) {
            return Component.translatable("exile_frontier.verb.repair_reach_gear.none");
        }
        long cost = fee(c, held);
        if (!Purse.pay(c.player(), cost)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return Component.translatable("exile_frontier.verb.repair_reach_gear.short");
        }
        c.town().settlement.market.addTreasury(cost);
        held.setDamageValue(0);
        c.level().playSound(null, c.entity().blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.7F, 1.2F);
        Cue.done(c.level(), c.entity().blockPosition());
        return Component.translatable("exile_frontier.verb.repair_reach_gear.done", held.getHoverName());
    }
}
