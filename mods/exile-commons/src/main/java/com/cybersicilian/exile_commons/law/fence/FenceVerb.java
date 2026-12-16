package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile.rules.crime.FenceRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.contraband.Contraband;
import com.cybersicilian.exile_commons.law.contraband.Smuggling;
import com.cybersicilian.exile_commons.resident.verbs.Verb;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The fence's verb ({@code exile_commons:fence}), one button in their talk box. Sell opens the fence's window
 * ({@link FenceSale}); with no marked goods on you, the fence says so instead. Wash, in its place at Fencing 45 while
 * you hold marked goods: the fee (a quarter of their honest price, by the price level and the fence's mood) comes
 * from your purse and the owner's mark comes off what you hold, so an honest shop takes it. The fence is marked over
 * their head for anyone carrying marked goods.
 */
final class FenceVerb implements Verb {
    static final ResourceLocation WASH = ExileCommons.id("fence_wash");

    @Override
    public Component label(Context c) {
        return line(washing(c).isEmpty() ? "button" : "wash");
    }

    @Override
    public List<ItemStack> icons(Context c) {
        ItemStack held = washing(c);
        if (!held.isEmpty()) return Purse.asCoins(fee(c, held));
        return nightMarket(c) ? List.of(Smuggling.wanted(c.level(), c.town())) : List.of();
    }

    /** Night Market (Smuggling 70, #2720): after dark the button shows the banned good the fence wants this week. */
    private static boolean nightMarket(Context c) {
        return LocalSky.isNightAt(c.level(), c.player().blockPosition()) && Contraband.level(c.player()) >= ContrabandRules.NIGHT_MARKET
                && !Smuggling.wanted(c.level(), c.town()).isEmpty();
    }

    /** Goods this fence buys on you: marked ones, or ones its town bans (#2720). */
    private static boolean goods(Context c) {
        return c.player().getInventory().hasAnyMatching(Law::stolen) || Smuggling.carries(c.player(), c.town().settlement.id);
    }

    @Override
    public Marks.Mark mark(Context c) {
        return goods(c) ? Marks.Mark.SHOP : Marks.Mark.NONE;
    }

    @Override
    @Nullable
    public Component press(Context c) {
        ItemStack held = washing(c);
        if (!held.isEmpty()) return wash(c, held);
        if (!goods(c)) return line("nothing");
        if (FenceSale.open(c.player(), c.entity(), c.town().settlement.id)) return null;
        return Component.translatable("exile_commons.talk.busy");
    }

    private static Component wash(Context c, ItemStack held) {
        if (!Purse.pay(c.player(), fee(c, held))) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return line("short");
        }
        Law.launder(held);
        NicheActs.credit(c.player(), WASH, null, 0);
        return Component.translatable("exile_commons.verb.fence.washed", held.getHoverName());
    }

    /** The marked goods in hand the fence would wash, once the player has Wash; empty otherwise. */
    private static ItemStack washing(Context c) {
        return FenceRules.washes(FenceSale.fencing(c.player())) ? c.holding(Law::stolen) : ItemStack.EMPTY;
    }

    private static long fee(Context c, ItemStack held) {
        return ShopLots.warePrice(FenceRules.washFee(FenceSale.honest(c.player(), held)), c.town().settlement.market.level(),
                Mood.priceFactor(c.person().needs.mood()));
    }

    private static Component line(String key) {
        return Component.translatable("exile_commons.verb.fence." + key);
    }
}
