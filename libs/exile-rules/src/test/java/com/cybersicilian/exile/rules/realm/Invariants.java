package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The spec's invariants, asserted after every turn. */
final class Invariants {
    private final Set<Long> emitted = new HashSet<>();
    private int lastNextId = -1;

    void check(RealmState s, List<RealmEvent> events, TurnConfig c) {
        events.forEach(e -> emitted.add(e.id()));
        String at = " at turn " + s.turn();
        s.checkSorted();
        assertTrue(s.nextId() >= lastNextId, "ids only increase" + at);
        lastNextId = s.nextId();
        Map<Integer, Holding> byId = new HashMap<>();
        s.holdings().forEach(h -> byId.put(h.id().v(), h));
        Map<Integer, Person> people = new HashMap<>();
        s.people().forEach(p -> people.put(p.id().v(), p));
        Map<Integer, House> houses = new HashMap<>();
        s.houses().forEach(h -> houses.put(h.id().v(), h));
        Set<LandId> seen = new HashSet<>();
        for (Holding h : s.holdings()) {
            assertTrue(h.id().v() < s.nextId(), "id below nextId" + at);
            for (LandId l : h.lands()) assertTrue(seen.add(l), "land " + l.v() + " in two baronies" + at);
            if (h.rank() != Rank.BARONY) assertTrue(h.lands().isEmpty(), "only baronies hold land" + at);
            Set<Integer> chain = new HashSet<>();
            Holding x = h;
            while (x.liege().isPresent()) {
                assertTrue(chain.add(x.id().v()), "vassal chain cycles at " + h.id() + at);
                Holding l = byId.get(x.liege().get().v());
                assertNotNull(l, "liege exists" + at);
                assertTrue(l.rank().compareTo(x.rank()) > 0, "rank rises toward the root" + at);
                x = l;
            }
            h.holder().ifPresent(p -> {
                Person holder = people.get(p.v());
                assertNotNull(holder, "holder exists" + at);
                assertTrue(holder.alive(), "dead " + p + " holds " + h.id() + at);
                assertTrue(c.culture(houses.get(holder.house().v()).culture()).landed(), "landless holder" + at);
            });
            assertTrue(h.opinion() >= -100 && h.opinion() <= 100, "opinion bounds" + at);
            assertTrue(h.legitimacy() >= 0 && h.legitimacy() <= 100, "legitimacy bounds" + at);
        }
        for (Person p : s.people()) assertTrue(p.id().v() < s.nextId(), "person id below nextId" + at);
        for (War w : s.wars()) {
            assertNotEquals(w.attacker(), w.defender(), "war sides differ" + at);
            List<HouseId> a = new ArrayList<>(w.alliesA());
            a.add(w.attacker());
            List<HouseId> d = new ArrayList<>(w.alliesD());
            d.add(w.defender());
            for (Pact p : s.pacts()) {
                if (p.kind() != Pact.Kind.ALLIANCE) continue;
                for (HouseId x : a) for (HouseId y : d) assertFalse(p.between(x, y), "war sides allied" + at);
            }
        }
        for (Claim cl : s.claims()) cited(cl.cause(), "claim" + at);
        for (Grudge g : s.grudges()) {
            cited(g.cause(), "grudge" + at);
            assertTrue(g.heat() > 0 && g.heat() <= 100, "heat bounds" + at);
        }
    }

    private void cited(Cause cause, String what) {
        assertTrue(cause.eventId() < 0 || emitted.contains(cause.eventId()), what + " cites an unseen event");
    }
}
