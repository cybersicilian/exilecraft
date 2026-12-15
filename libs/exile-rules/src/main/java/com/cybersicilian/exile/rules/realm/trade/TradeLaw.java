package com.cybersicilian.exile.rules.realm.trade;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Pact;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * How goods cross between two realms (docs/realms.md R3 tolls and R5 war; plans/realm-politics-deepening.md): the
 * realms' law on the roads, read from how their houses stand ({@link Relations#tie}, -100..100). Trade is free within a
 * realm, between allies, under a trade pact (#1916) and across land no realm holds. Between realms at war the border
 * is shut; a realm shuts it too on the enemy of an ally at war, though it stays out of the fight itself; and so it is
 * once standing falls to {@link #EMBARGO_AT}: an embargo. Otherwise the realm goods enter takes a toll, a share of each
 * unit's price, 2‰ for every point of standing below {@link #FREE_AT}, at most {@link #MOST}.
 *
 * <p>Pure, and read from the records alone, so the same records give the same law. The sandbox applies it (Commons'
 * trade along its town links); it changes nothing in the world turn, whose golden histories stay as they are.
 */
public final class TradeLaw {
    /** Standing at or above which no toll is taken. */
    public static final int FREE_AT = 60;
    /** Standing at or below which a realm bars the other's goods. */
    public static final int EMBARGO_AT = -60;
    /** The highest toll, permille of the price. */
    public static final int MOST = 250;

    private TradeLaw() {
    }

    /** Whether goods pass freely, for a toll, or not at all. */
    public enum Kind { OPEN, TOLLED, CLOSED }

    /**
     * Why: land no realm holds, one realm, an alliance, the realms' standing, an embargo, a war, a trade pact, an
     * embargo kept for an ally at war.
     */
    public enum Why { UNCLAIMED, SAME_REALM, ALLIANCE, STANDING, EMBARGO, WAR, PACT, ALLY_AT_WAR }

    /** The law on one crossing: its kind, the toll in permille of the price (0 unless TOLLED), why, and the standing. */
    public record Passage(Kind kind, int tollPermille, Why why, int standing) {
        public Passage {
            if (tollPermille < 0 || tollPermille > MOST || (kind == Kind.TOLLED) != (tollPermille > 0)) {
                throw new IllegalArgumentException("a toll is taken only on a TOLLED crossing, up to " + MOST + "‰");
            }
        }
    }

    /** The law on goods carried from {@code from} into {@code to}. */
    public static Passage between(Index ix, LandId from, LandId to) {
        Optional<HouseId> a = ix.realmHouse(from);
        Optional<HouseId> b = ix.realmHouse(to);
        if (a.isEmpty() || b.isEmpty()) return new Passage(Kind.OPEN, 0, Why.UNCLAIMED, 0);
        return of(ix, a.get(), b.get());
    }

    /** The law between two houses' realms; the same both ways, since standing is. */
    public static Passage of(Index ix, HouseId a, HouseId b) {
        if (a.equals(b)) return new Passage(Kind.OPEN, 0, Why.SAME_REALM, 100);
        Relations rel = ix.rel();
        int r = rel.tie(a, b);
        if (rel.atWar(a, b)) return new Passage(Kind.CLOSED, 0, Why.WAR, r);
        if (rel.pact(a, b, Pact.Kind.ALLIANCE).isPresent()) return new Passage(Kind.OPEN, 0, Why.ALLIANCE, r);
        if (rel.embargoed(a, b)) return new Passage(Kind.CLOSED, 0, Why.ALLY_AT_WAR, r);
        if (r <= EMBARGO_AT) return new Passage(Kind.CLOSED, 0, Why.EMBARGO, r);
        if (rel.pact(a, b, Pact.Kind.TRADE).isPresent()) return new Passage(Kind.OPEN, 0, Why.PACT, r);
        int toll = toll(r);
        return new Passage(toll > 0 ? Kind.TOLLED : Kind.OPEN, toll, Why.STANDING, r);
    }

    /** The toll at a standing, permille of the price: 0 at {@link #FREE_AT} and up, 120 at 0, {@link #MOST} at most. */
    public static int toll(int standing) {
        return Math.max(0, Math.min(MOST, (FREE_AT - standing) * 2));
    }

    /** Each realm bordering {@code house}'s, with the law between them, by house. */
    public static Map<HouseId, Passage> neighbours(Index ix, HouseId house) {
        Map<HouseId, Passage> out = new TreeMap<>();
        for (Holding t : ix.tops()) {
            ix.houseOf(t).filter(h -> !h.equals(house) && !out.containsKey(h) && ix.rel().borders(house, h))
                    .ifPresent(h -> out.put(h, of(ix, house, h)));
        }
        return out;
    }
}
