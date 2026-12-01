package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.Optional;

/**
 * Step 2: each vassal's seat sends its liege's seat a share of its income. Coins only move; none are made: the tithe
 * draws on the season's {@link Purses}, so it never takes more than the seat has left.
 */
final class Tithe {
    private Tithe() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        for (Holding v : ix.s.holdings()) {
            if (v.liege().isEmpty() || v.holder().equals(ix.holding(v.liege().get()).holder())) continue;
            Holding l = ix.holding(v.liege().get());
            Optional<TownView> from = ix.seatTown(v);
            Optional<TownView> to = ix.seatTown(l);
            if (from.isEmpty() || to.isEmpty() || from.get().id().equals(to.get().id())) continue;
            long copper = Math.min(x.purse(from.get()),
                    from.get().incomeCopper() * v.titheRatePermille() / 1000);
            if (copper <= 0) continue;
            x.emit(new TitheMoved(x.head(0, from.get().land(), v.id().v(), l.id().v()), v.id(), l.id(),
                    from.get().id(), to.get().id(), copper));
        }
    }

    /** The rate a liege's holder sets for a vassal of this people: fair, +50‰ if GREEDY, −50‰ if GENEROUS. */
    static int rateFor(Index ix, Holding liege, Culture vassalPeople) {
        Person p = liege.holder().map(ix::person).orElse(null);
        int rate = vassalPeople.fairTithe();
        if (p != null && p.has(TraitTag.GREEDY)) rate += 50;
        if (p != null && p.has(TraitTag.GENEROUS)) rate -= 50;
        return Math.max(0, rate);
    }
}
