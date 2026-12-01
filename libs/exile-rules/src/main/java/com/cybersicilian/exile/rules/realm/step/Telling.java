package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.EpithetEarned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PeaceMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Side;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Step 13: deeds earn epithets (three sieges taken: the Breaker; a contest won in defence: the Unbowed), and the
 * season's events are budgeted so each realm has at most {@code majorsPerRealm} major (told) events; the rest are
 * quieted just below the major line. Rumours spread for salience/10 seasons in the glue.
 */
public final class Telling {
    public static final String BREAKER = "epithet.the_breaker";
    public static final String UNBOWED = "epithet.the_unbowed";

    private Telling() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> named = new HashSet<>();
        for (RealmEvent e : x.prior) {
            if (!(e instanceof PeaceMade pm) || pm.casus() != War.Casus.CONTEST) continue;
            if (pm.winner() != Side.DEFENDER) continue;
            HouseId defender = new HouseId((int) (long) e.figures().get(1));
            ix.ruler(defender).filter(p -> p.epithetKey().isEmpty())
                    .ifPresent(p -> earn(x, p, UNBOWED, named));
        }
        for (Person p : ix.s.people()) {
            if (p.alive() && p.epithetKey().isEmpty() && p.deedCount("siege") >= 3) earn(x, p, BREAKER, named);
        }
    }

    private static void earn(Ctx x, Person p, String key, Set<Integer> named) {
        if (!named.add(p.id().v())) return;
        x.emit(new EpithetEarned(x.head(40, Vitals.home(x.ix, p.house()), p.id().v()), p.id(), key));
    }

    /** Quiets events past each realm's season budget of major events, most salient kept first. */
    public static List<RealmEvent> budget(Index ix, List<RealmEvent> all) {
        int major = ix.c.tuning().majorSalience();
        List<RealmEvent> loud = new ArrayList<>(all.stream().filter(e -> e.salience() >= major).toList());
        loud.sort(Comparator.comparingInt(RealmEvent::salience).reversed().thenComparingLong(RealmEvent::id));
        Map<Integer, Integer> told = new HashMap<>();
        Set<Long> quiet = new HashSet<>();
        for (RealmEvent e : loud) {
            int realm = e.where().equals(LandId.NONE) ? -1
                    : ix.realmHouse(e.where()).map(HouseId::v).orElse(-2 - e.where().v());
            int n = told.merge(realm, 1, Integer::sum);
            if (n > ix.c.tuning().majorsPerRealm()) quiet.add(e.id());
        }
        if (quiet.isEmpty()) return all;
        List<RealmEvent> out = new ArrayList<>(all.size());
        for (RealmEvent e : all) out.add(quiet.contains(e.id()) ? Apply.withSalience(e, major - 1) : e);
        return out;
    }
}
