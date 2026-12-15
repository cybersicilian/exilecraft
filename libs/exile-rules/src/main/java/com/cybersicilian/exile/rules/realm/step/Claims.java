package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimGained;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimLapsed;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 8: LOST and MARRIAGE claims lapse after their people's memory, BLOOD after three generations (strength 3 only
 * once pressed); claims on vanished titles or held by ended houses lapse. A realm holding half a de jure duchy gains a
 * DE_JURE claim on the rest of it, which lapses when that is no longer true. A crafty or ambitious ruler now and then
 * forges a claim on a neighbour's barony in reach, by the same rule a player's FABRICATE follows (#2312).
 */
final class Claims {
    /** Seasons a house waits between forged claims. */
    static final int FORGE_GAP = 4;
    /** Chance a forgery is found out and the wronged house swears a grudge, permille. */
    static final int FORGE_FOUND_PERMILLE = 250;
    /** How hot a forgery's grudge runs. */
    static final int FORGE_HEAT = 40;
    /** Chance a crafty or ambitious ruler forges a claim in a season, permille. */
    static final int FORGE_PERMILLE = 40;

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
                    case LOST, MARRIAGE, FORGED, TRIBUTE -> age > memory;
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
        forgeries(x, dejure);
    }

    /**
     * Each realm whose ruler is crafty or ambitious and no player leads may, by the dice, forge a claim on a barony of
     * another realm within reach of its seat, one it has no claim on (nor gains a de jure one on this season).
     */
    private static void forgeries(Ctx x, Set<Long> dejure) {
        Index ix = x.ix;
        for (Holding t : ix.tops()) {
            Person r = t.holder().map(ix::person).orElse(null);
            if (r == null) continue;
            HouseId h = r.house();
            if (x.player(h) || !ix.realm(h).map(m -> m.id().equals(t.id())).orElse(false)) continue;
            if (!r.has(TraitTag.CRAFTY) && !r.has(TraitTag.AMBITIOUS)) continue;
            if (x.roll(h.v(), 2) * 1000 >= FORGE_PERMILLE) continue;
            LandId home = ix.seat(t);
            List<Holding> in = ix.s.holdings().stream().filter(g -> g.rank() == Rank.BARONY
                    && !dejure.contains(key(h, g.id())) && forgeable(x, h, g, home)).toList();
            if (!in.isEmpty()) forge(x, h, in.get(x.pick(h.v(), 3, in.size())));
        }
    }

    /**
     * Whether {@code h} may forge a claim on {@code g} from {@code home}: a holding of another realm within reach, on
     * which the house holds no claim, and no forgery of its own in the last {@link #FORGE_GAP} seasons.
     */
    static boolean forgeable(Ctx x, HouseId h, Holding g, LandId home) {
        Index ix = x.ix;
        if (ix.houseOf(ix.top(g)).equals(Optional.of(h)) || ix.houseOf(g).equals(Optional.of(h))) return false;
        for (Claim c : ix.s.claims()) {
            if (!c.house().equals(h)) continue;
            boolean recent = c.kind() == Claim.Kind.FORGED && c.sinceTurn() > x.turn - FORGE_GAP;
            if (c.on().equals(g.id()) || recent) return false;
        }
        return ix.geo.hops(home, ix.seat(g)) <= x.t.reachHops();
    }

    /** A forged claim; found out (by the dice), the holder's house swears a grudge. */
    static void forge(Ctx x, HouseId h, Holding g) {
        Index ix = x.ix;
        ClaimGained made = x.claim(h, g.id(), Claim.Kind.FORGED, 1, null);
        Optional<HouseId> wronged = ix.houseOf(g);
        if (wronged.isPresent() && x.roll(g.id().v(), 1) * 1000 < FORGE_FOUND_PERMILLE) {
            x.grudge(wronged.get(), h, Grudge.Tag.BETRAYED, FORGE_HEAT, Optional.empty(), made.cause(), ix.seat(g));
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
