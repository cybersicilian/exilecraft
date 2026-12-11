package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Gemcutter's verb ({@code exile_commons:buy_gems}, #1512), a Sell Gem button: buys one cut gem the player holds
 * and pays from the town treasury by its purity ({@link VerbRules#gemPrice}: {@code copper} for a cracked stone,
 * doubling each step to perfect), up to {@code per_day} a day for the town. Trade is a lawful coin source; the
 * coins move from the treasury, none are made, and no gem becomes money (#1523: beads are not gems).
 */
final class BuyGems implements Verb {
    @Override
    public Component press(Context c) {
        ItemStack held = c.holding(s -> GemStacks.gem(s).isPresent());
        if (held.isEmpty()) return line("bring");
        String key = c.tally(false);
        if (c.used(key) >= Math.max(1, c.spec().perDay())) return line("full");
        int step = GemStacks.purity(held).map(GemStacks.PURITIES::indexOf).orElse(0);
        long pay = Verbs.price(c, VerbRules.gemPrice(c.spec().copper() > 0 ? c.spec().copper() : 15, step));
        if (!Verbs.payFromTreasury(c, pay)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return line("broke");
        }
        c.use(key);
        held.shrink(1);
        Cue.done(c.level(), c.entity().blockPosition());
        return line("thanks");
    }

    private static Component line(String key) { return Component.translatable("exile_commons.verb.buy_gems." + key); }
}
