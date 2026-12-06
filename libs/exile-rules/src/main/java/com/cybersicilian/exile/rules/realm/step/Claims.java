package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimLapsed;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 8: LOST and MARRIAGE claims lapse after their people's memory, BLOOD after three generations (strength 3 only
 * once pressed); claims on vanished titles or held by ended houses lapse. A realm holding half a de jure duchy gains a
 * DE_JURE claim on the rest of it, which lapses when that is no longer true.
 */
final class Claims {
    private Claims() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Long> dejure = dejure(ix);
        for (Claim c : ix.s.claims()) {
            Holding on = ix.holding(c.on());
            int age = x.turn - c.sinceTurn();
            boolean lapse = on == null || !ix.house(c.house()).living()
                    || ix.houseOf(on).equals(Optional.of(c.house()));
            if (!lapse) {
                int memory = ix.cultureOf(c.house()).claimMemory();
                lapse = switch (c.kind()) {
                    case LOST, MARRIAGE, FORGED -> age > memory;
                    case BLOOD -> c.strength() < 3 && age > x.t.bloodLapse();
                    case DE_JURE -> !dejure.contains(key(c.house(), c.on()));
                };
            }
            if (lapse) {
                LandId where = on == null ? LandId.NONE : ix.seat(on);
                x.emit(new ClaimLapsed(x.head(5, where, List.of(c.cause()), c.house().v(), c.on().v()), c.house(),
                        c.on(), c.kind()));
            }
        }
        Set<Long> have = new HashSet<>();
        for (Claim c : ix.s.claims()) if (c.kind() == Claim.Kind.DE_JURE) have.add(key(c.house(), c.on()));
        for (Long k : dejure) {
            if (have.contains(k)) continue;
            HouseId h = new HouseId((int) (k >>> 32));
            HoldingId on = new HoldingId((int) (long) k);
            x.claim(h, on, Claim.Kind.DE_JURE, 1, null);
        }
    }

    /** (house, barony) pairs where the house's realms hold half a de jure duchy and another realm holds the barony. */
    static Set<Long> dejure(Index ix) {
        Set<Long> out = new java.util.TreeSet<>();
        for (Holding t : ix.tops()) {
            Optional<HouseId> h = ix.houseOf(t);
            if (h.isEmpty()) continue;
            List<LandId> mine = ix.lands(t);
            for (List<LandId> duchy : ix.s.deJure().duchies().values()) {
                long held = duchy.stream().filter(mine::contains).count();
                if (held * 2 < duchy.size()) continue;
                for (LandId l : duchy) {
                    if (mine.contains(l)) continue;
                    ix.barony(l).filter(b -> !ix.houseOf(ix.top(b)).equals(h))
                            .ifPresent(b -> out.add(key(h.get(), b.id())));
                }
            }
        }
        return out;
    }

    private static long key(HouseId h, HoldingId on) {
        return ((long) h.v() << 32) | on.v();
    }
}
