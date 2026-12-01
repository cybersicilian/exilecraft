package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeFaded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeatDrift;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactBroken;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactMade;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Step 4: realms that stand well together and share a marriage or an enemy ally; alliances that sour break, and the
 * betrayed side swears a grudge. Grudges cool by their people's decay, never below 10 while the wronged lives.
 */
final class Relate {
    private Relate() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Relations rel = x.rel();
        List<HouseId> realms = new ArrayList<>(new TreeSet<>(ix.tops().stream()
                .map(ix::houseOf).flatMap(Optional::stream).toList()));
        for (int i = 0; i < realms.size(); i++) {
            for (int j = i + 1; j < realms.size(); j++) pair(x, rel, realms.get(i), realms.get(j));
        }
        List<HeatDrift> heats = new ArrayList<>();
        for (Grudge g : ix.s.grudges()) {
            int heat = g.heat() - ix.cultureOf(g.holder()).grudgeDecay();
            boolean wrongedLives = g.wronged().map(ix::person).map(Person::alive).orElse(false);
            if (wrongedLives) heat = Math.max(10, heat);
            if (heat <= 0 || !ix.house(g.holder()).living()) {
                x.emit(new GrudgeFaded(x.head(5, LandId.NONE, List.of(g.cause()), g.holder().v(), g.against().v()),
                        g.id()));
            } else if (heat != g.heat()) {
                heats.add(new HeatDrift(g.id(), Math.min(100, heat)));
            }
        }
        if (!heats.isEmpty()) x.emit(new Drifted(x.head(0, LandId.NONE), List.of(), heats, List.of()));
    }

    private static void pair(Ctx x, Relations rel, HouseId a, HouseId b) {
        Index ix = x.ix;
        int r = rel.tie(a, b);
        Optional<Pact> alliance = rel.pact(a, b, Pact.Kind.ALLIANCE);
        LandId where = Vitals.home(ix, a);
        if (alliance.isPresent() && r < 20) {
            long pa = ix.realm(a).map(ix::power).orElse(0L);
            long pb = ix.realm(b).map(ix::power).orElse(0L);
            HouseId breaker = pa > pb || (pa == pb && a.compareTo(b) < 0) ? a : b;
            HouseId other = breaker.equals(a) ? b : a;
            PactBroken pb2 = x.emit(new PactBroken(x.head(40, where, breaker.v(), other.v()), breaker, other,
                    Pact.Kind.ALLIANCE));
            x.grudge(other, breaker, Grudge.Tag.BETRAYED, 70, ix.ruler(other).map(Person::id), pb2.cause(), where);
        } else if (alliance.isEmpty() && r >= 60 && !rel.atWar(a, b)) {
            boolean married = married(ix, a, b);
            if (married || rel.sharedEnemy(a, b)) {
                Pact p = new Pact(a, b, Pact.Kind.ALLIANCE, x.turn + x.t.allianceTurns(), married);
                x.emit(new PactMade(x.head(25, where, a.v(), b.v()), p));
            }
        }
    }

    /** Whether a living couple joins the two houses. */
    static boolean married(Index ix, HouseId a, HouseId b) {
        for (Person p : ix.members(a)) {
            Person s = p.spouse().map(ix::person).orElse(null);
            if (s != null && s.alive() && s.house().equals(b)) return true;
        }
        return false;
    }
}
