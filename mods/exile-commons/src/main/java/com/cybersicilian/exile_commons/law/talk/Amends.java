package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Persuasion;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Putting a wrong right with a townsperson (docs/crime/talk.md § Give it back, § Make amends): handing back goods taken
 * from them or their town, and paying to win back regard lost to what you did (a threat, a theft they saw).
 */
final class Amends {
    static final String RETURN = LawTalk.PREFIX + "return", AMENDS = LawTalk.PREFIX + "amends";

    private Amends() {}

    /** Give it back, with the goods' icon, while the player holds something taken from them or their town. */
    static Optional<Talk.Option> returnOption(Ask a) {
        return owned(a) ? Optional.of(new Talk.Option(RETURN, Ask.line(TalkLines.RETURN), List.of(a.held().copyWithCount(1))))
                : Optional.empty();
    }

    /** Make amends, with its price in beads, while they think less of the player than they did at first. */
    static Optional<Talk.Option> amendsOption(Ask a) {
        int lost = lost(a);
        return lost > 0 ? Optional.of(new Talk.Option(AMENDS, Ask.line(TalkLines.AMENDS), Ask.coins(Persuasion.amendsCost(lost))))
                : Optional.empty();
    }

    /**
     * The held stack goes back, unmarked, into the town's stores; they think better of the player, and when
     * {@code settles} (the case they hold is about these goods) they drop their reports.
     */
    static Component giveBack(Ask a, boolean settles) {
        if (!owned(a)) return Ask.line(TalkLines.ANYTHING);
        ItemStack goods = a.held().copy();
        a.player().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        TownStock.put(a.level(), a.town(), Law.launder(goods), false);   // what doesn't fit their stores is theirs to keep
        a.regard(Persuasion.RETURN_REGARD);
        Cue.took(a.level(), a.entity().blockPosition());
        boolean dropped = settles && Law.silence(a.level(), a.entity().getUUID(), a.me(), LawEnds.Silence.TALKED_ROUND) > 0;
        return Ask.line(dropped ? TalkLines.RETURN_DONE : TalkLines.RETURN_THANKS);
    }

    /** Pays the price into the town's treasury and sets their regard back to their first impression. */
    static Component makeAmends(Ask a) {
        int lost = lost(a);
        if (lost <= 0) return Ask.line(TalkLines.ANYTHING);
        long price = Persuasion.amendsCost(lost);
        if (!Purse.pay(a.player(), price)) {
            Cue.no(a.player(), a.entity(), Why.EMPTY);
            return Ask.line(TalkLines.SHORT);
        }
        a.town().settlement.market.addTreasury(price);
        a.regard(lost);
        return Ask.line(TalkLines.AMENDS_DONE);
    }

    /** The held item carries this person's or their town's mark. */
    private static boolean owned(Ask a) {
        ItemStack held = a.held();
        return !held.isEmpty()
                && Law.stolenFrom(held).filter(o -> o.equals(a.entity().getUUID()) || o.equals(a.townId())).isPresent();
    }

    /** Regard lost below their first impression; 0 when nothing has passed between them, or they think as well of you. */
    private static int lost(Ask a) {
        if (!a.person().relationships.containsKey(a.me())) return 0;
        return Math.max(0, Relationship.firstImpression.of(a.person(), a.me()) - a.regard());
    }
}
