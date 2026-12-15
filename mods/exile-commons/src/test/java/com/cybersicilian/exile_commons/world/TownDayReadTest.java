package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The game reads the database's town day back (#2324): needs, a grown child's bedroom, and who lives where. */
class TownDayReadTest {
    private static Map<String, Object> row(UUID town, UUID person, double need, boolean ownRoom) {
        Map<String, Object> r = new HashMap<>();
        r.put("town", town.toString());
        r.put("person", person.toString());
        for (String n : List.of("need_food", "need_home", "need_work", "need_safety", "need_community")) r.put(n, need);
        r.put("own_room", ownRoom);
        return r;
    }

    @Test
    void aSettledPersonTakesTheDatabasesNeedsAndBedroom() {
        Settlement s = new Settlement(UUID.randomUUID(), "Fair", 1000);
        Townsperson grown = new Townsperson(UUID.randomUUID(), null), unknown = new Townsperson(UUID.randomUUID(), null);
        grown.ownsBedroom = false;
        s.people.add(grown);
        s.people.add(unknown);
        s.freeBedrooms = 1;
        var days = EconomySync.days(List.of(row(s.id, grown.id, 12, true), row(s.id, unknown.id, -1, true)));
        assertEquals(1, days.size(), "needs below zero are not the database's yet");
        assertTrue(EconomySync.settle(s, days));
        assertEquals(12, grown.needs.food);
        assertEquals(12, grown.needs.community);
        assertTrue(grown.ownsBedroom);
        assertEquals(0, s.freeBedrooms);
        assertEquals(50, unknown.needs.food);
    }

    @Test
    void anOlderModuleSettlesNobody() {
        Settlement s = new Settlement(UUID.randomUUID(), "Fair", 1000);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        s.people.add(p);
        Map<String, Object> old = new HashMap<>();
        old.put("town", s.id.toString());
        old.put("person", p.id.toString());
        assertFalse(EconomySync.settle(s, EconomySync.days(List.of(old))));
    }

    @Test
    void aMoveTakesTheLedgerEntryToTheNewTown() {
        Settlement grim = new Settlement(UUID.randomUUID(), "Grim", 0), fair = new Settlement(UUID.randomUUID(), "Fair", 0);
        Townsperson ana = new Townsperson(UUID.randomUUID(), null);
        grim.people.add(ana);
        fair.freeBedrooms = 1;
        Map<String, Object> m = new HashMap<>();
        m.put("person", ana.id.toString());
        m.put("from_town", grim.id.toString());
        m.put("to_town", fair.id.toString());
        EconomySync.Moved moved = EconomySync.moved(List.of(m)).get(0);
        assertTrue(EconomySync.move(grim, fair, moved.person()).isPresent());
        assertTrue(grim.people.isEmpty());
        assertEquals(1, grim.freeBedrooms);
        assertEquals(List.of(ana), fair.people);
        assertEquals(0, fair.freeBedrooms);
        assertFalse(ana.housed);
        assertTrue(EconomySync.move(grim, fair, moved.person()).isEmpty(), "once");
    }

    @Test
    void aTownTheDatabaseRunsPicksNoMigrantAndSettlesNoNeeds() {
        Settlement s = new Settlement(UUID.randomUUID(), "Grim", 0);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.needs.food = p.needs.home = p.needs.work = p.needs.safety = p.needs.community = 5;
        s.people.add(p);
        s.day = 2;
        var simulated = Settlement.SIMULATED;
        var dayRun = Settlement.DAY_RUN;
        try {
            Settlement.SIMULATED = t -> t == s;
            Settlement.DAY_RUN = t -> t == s;
            var report = s.step(CommodityRegistry.defaults(), Profession.defaults(), UUID::randomUUID);
            assertTrue(report.migrant().isEmpty(), "the database's dawn picks and moves them");
            assertEquals(5, p.needs.food);
            assertEquals(5, p.needs.safety);
        } finally {
            Settlement.SIMULATED = simulated;
            Settlement.DAY_RUN = dayRun;
        }
    }
}
