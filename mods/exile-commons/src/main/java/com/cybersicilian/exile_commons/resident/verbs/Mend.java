package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Mender's verb ({@code exile_commons:mend}), like Terraria's Nurse: a Heal button with the fee's coins after
 * it. Pressing it pays from your purse and loose coins, and every part is healed in full with what only a healer
 * cures cured ({@link ExileBody#mend}). The fee is {@code copper} a point of health missing and ten times that a
 * sickness, by the price level and their mood; the coins go to the town.
 */
final class Mend implements Verb {
    @Override
    public List<ItemStack> icons(Context c) {
        ExileBody.Ailing ailing = ExileBody.ailing(c.player());
        return ailing.well() ? List.of() : Purse.asCoins(fee(c, ailing));
    }

    @Override
    public Component press(Context c) {
        ExileBody.Ailing ailing = ExileBody.ailing(c.player());
        if (ailing.well()) return Component.translatable("exile_commons.verb.mend.fine");
        long fee = fee(c, ailing);
        if (!Purse.pay(c.player(), fee)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return Component.translatable("exile_commons.verb.mend.short");
        }
        c.town().settlement.market.addTreasury(fee);
        ExileBody.mend(c.player());
        return Component.translatable("exile_commons.verb.mend.done");
    }

    private static long fee(Context c, ExileBody.Ailing ailing) {
        long perHealth = c.spec().copper() > 0 ? c.spec().copper() : 2;
        return Verbs.price(c, VerbRules.mendFee(ailing.missing(), ailing.sicknesses().size(), perHealth));
    }
}
