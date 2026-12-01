package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * How two houses' realms stand: R = mean(border town ties) + 20·alliance + 15·marriage − 30·alwaysHostile −
 * Σ grudge heat/5, clamped to -100..100. Computed fresh from the frozen state and the world's ties.
 */
public final class Relations {
    private final Index ix;
    private final Map<Long, long[]> border = new HashMap<>();
    private final Map<Long, Integer> ties = new HashMap<>();

    Relations(Index ix) {
        this.ix = ix;
        Map<Integer, TownView> towns = new HashMap<>();
        for (TownView t : ix.w.towns()) towns.put(t.id().v(), t);
        for (TieView tie : ix.w.ties()) {
            TownView a = towns.get(tie.a().v());
            TownView b = towns.get(tie.b().v());
            if (a == null || b == null || ix.geo.hops(a.land(), b.land()) > 1) continue;
            Optional<HouseId> ha = ix.realmHouse(a.land());
            Optional<HouseId> hb = ix.realmHouse(b.land());
            if (ha.isEmpty() || hb.isEmpty() || ha.equals(hb)) continue;
            long[] acc = border.computeIfAbsent(key(ha.get(), hb.get()), k -> new long[2]);
            acc[0] += tie.standing();
            acc[1]++;
        }
    }

    private static long key(HouseId a, HouseId b) {
        int lo = Math.min(a.v(), b.v());
        int hi = Math.max(a.v(), b.v());
        return ((long) lo << 32) | hi;
    }

    /** Whether the two realms share a border with towns on both sides. */
    public boolean borders(HouseId a, HouseId b) {
        return border.containsKey(key(a, b));
    }

    /** R between two houses' realms. A landless side (Starwatch) brings its people's baseline instead of borders. */
    public int tie(HouseId a, HouseId b) {
        if (a.equals(b)) return 100;
        return ties.computeIfAbsent(key(a, b), k -> computeTie(a, b));
    }

    private int computeTie(HouseId a, HouseId b) {
        long[] acc = border.get(key(a, b));
        long r = acc == null || acc[1] == 0 ? 0 : acc[0] / acc[1];
        boolean la = ix.realm(a).isEmpty();
        boolean lb = ix.realm(b).isEmpty();
        if (la || lb) {
            r = la && lb ? (ix.cultureOf(a).baseline() + ix.cultureOf(b).baseline()) / 2
                    : ix.cultureOf(la ? a : b).baseline();
        }
        if (pact(a, b, Pact.Kind.ALLIANCE).isPresent()) r += 20;
        if (pact(a, b, Pact.Kind.ALLIANCE).map(Pact::marriage).orElse(false)) r += 15;
        if (ix.cultureOf(a).hostileTo(ix.cultureOf(b))) r -= 30;
        r -= (heat(a, b) + heat(b, a)) / 5;
        return (int) Math.max(-100, Math.min(100, r));
    }

    public Optional<Pact> pact(HouseId a, HouseId b, Pact.Kind kind) {
        for (Pact p : ix.s.pacts()) if (p.kind() == kind && p.between(a, b)) return Optional.of(p);
        return Optional.empty();
    }

    public boolean allied(HouseId a, HouseId b) {
        return pact(a, b, Pact.Kind.ALLIANCE).isPresent();
    }

    /** Heat of the grudges {@code holder} bears {@code against}. */
    public int heat(HouseId holder, HouseId against) {
        int h = 0;
        for (Grudge g : ix.s.grudges()) if (g.holder().equals(holder) && g.against().equals(against)) h += g.heat();
        return h;
    }

    public Optional<War> warOf(HouseId h) {
        for (War w : ix.s.wars()) if (w.involves(h)) return Optional.of(w);
        return Optional.empty();
    }

    public boolean atWar(HouseId a, HouseId b) {
        for (War w : ix.s.wars()) {
            boolean aA = w.attacker().equals(a) || w.alliesA().contains(a);
            boolean aD = w.defender().equals(a) || w.alliesD().contains(a);
            boolean bA = w.attacker().equals(b) || w.alliesA().contains(b);
            boolean bD = w.defender().equals(b) || w.alliesD().contains(b);
            if ((aA && bD) || (aD && bA)) return true;
        }
        return false;
    }

    /** Whether some third house is at war with both. */
    public boolean sharedEnemy(HouseId a, HouseId b) {
        for (War w : ix.s.wars()) {
            for (HouseId x : new HouseId[]{w.attacker(), w.defender()}) {
                if (!x.equals(a) && !x.equals(b) && atWar(a, x) && atWar(b, x)) return true;
            }
        }
        return false;
    }
}
