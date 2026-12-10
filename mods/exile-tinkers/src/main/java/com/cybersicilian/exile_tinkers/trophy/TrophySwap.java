package com.cybersicilian.exile_tinkers.trophy;

import com.cybersicilian.exile.rules.combat.TrophyLadder;
import com.cybersicilian.exile.rules.combat.TrophyLadder.Trophy;
import com.cybersicilian.exile_commons.resident.verbs.Verb;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Tinker-Smith's verb ({@code exile_tinkers:trophy_swap}, #2984): hold a boss's trophy part and press Swap, and he
 * trades it for the next trophy of the same rung (combat-classes.md: "so nobody farms a boss for the wrong part"). The
 * button shows the part you would get and the fee; pressing again walks the rung. The fee is the spec's {@code copper}
 * (else {@link #PER_RUNG}) a rung, by the price level and his mood; the coins go to the town.
 */
final class TrophySwap implements Verb {
    static final String ID = "exile_tinkers:trophy_swap";
    /** Copper a rung when the Tinker-Smith's JSON names no fee. */
    private static final long PER_RUNG = 100;

    static void install() {
        Verbs.register(ID, new TrophySwap());
    }

    /** What the player holds, its trophy, and the trophy a swap would give. */
    private record Offer(ItemStack held, Trophy<TrophyParts.Part> trophy, Trophy<TrophyParts.Part> next) {
    }

    private static Optional<Offer> offer(Context c) {
        TrophyParts parts = TrophyParts.INSTANCE;
        ItemStack held = c.holding(s -> parts.of(s).isPresent());
        if (held.isEmpty()) return Optional.empty();
        Trophy<TrophyParts.Part> trophy = parts.of(held).orElseThrow();
        return TrophyLadder.nextSwap(trophy, parts.ladder()).map(next -> new Offer(held, trophy, next));
    }

    private static long fee(Context c, Trophy<?> trophy) {
        long perRung = c.spec().copper() > 0 ? c.spec().copper() : PER_RUNG;
        return Verbs.price(c, TrophyLadder.swapFee(trophy, perRung));
    }

    @Override
    public List<ItemStack> icons(Context c) {
        return offer(c).map(o -> {
            List<ItemStack> out = new ArrayList<>();
            ItemStack next = o.next().part().stack();
            if (!next.isEmpty()) out.add(next);
            out.addAll(Purse.asCoins(fee(c, o.trophy())));
            return out;
        }).orElse(List.of());
    }

    @Override
    public Component press(Context c) {
        TrophyParts parts = TrophyParts.INSTANCE;
        if (c.holding(s -> parts.of(s).isPresent()).isEmpty()) {
            return Component.translatable("exile_tinkers.verb.trophy_swap.none");
        }
        Optional<Offer> offer = offer(c);
        if (offer.isEmpty()) return Component.translatable("exile_tinkers.verb.trophy_swap.alone");
        Offer o = offer.get();
        ItemStack given = o.next().part().stack();
        if (given.isEmpty()) return Component.translatable("exile_tinkers.verb.trophy_swap.alone");
        long fee = fee(c, o.trophy());
        if (!Purse.pay(c.player(), fee)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return Component.translatable("exile_tinkers.verb.trophy_swap.short");
        }
        c.town().settlement.market.addTreasury(fee);
        o.held().shrink(1);
        Component name = given.getHoverName();
        if (!c.player().getInventory().add(given)) c.player().drop(given, false);
        return Component.translatable("exile_tinkers.verb.trophy_swap.done", name);
    }
}
