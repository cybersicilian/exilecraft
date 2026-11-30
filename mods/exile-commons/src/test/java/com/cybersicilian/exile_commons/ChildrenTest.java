package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Children born in town (#674): no work or watch while young, a shared room, then a room of their own or the road. */
class ChildrenTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final Map<String, Profession> JOBS = Profession.defaults();

    private static Settlement town() {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 1000);
        s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.rooms.put(RoomType.KITCHEN, 4);
        s.rooms.put(RoomType.WORKSHOP, 4);
        s.market.setStock("meals", 500);
        s.market.setStock("grain", 500);
        s.safety = 100;
        s.community = 100;
        return s;
    }

    @Test
    void aChildSharesARoomAndNeitherWorksNorStandsGuard() {
        Settlement s = town();
        Townsperson child = s.bear(UUID.randomUUID(), 5);
        assertTrue(child.spawnPending);
        assertFalse(child.ownsBedroom);
        for (int i = 0; i < 3; i++) s.step(GOODS, JOBS, UUID::randomUUID);
        assertTrue(child.isChild(s.day));
        assertNull(child.profession, "children don't take jobs");
        s.keepWatch();
        assertNull(child.profession, "children aren't drafted into the watch");
        assertEquals(0, s.freeBedrooms);
        assertTrue(s.remove(child.id).isPresent());
        assertEquals(0, s.freeBedrooms, "a child leaving frees no room: they had none");
    }

    @Test
    void comingOfAgeTakesAFreeBedroomFirst() {
        Settlement s = town();
        Townsperson child = s.bear(UUID.randomUUID(), 2);
        s.step(GOODS, JOBS, UUID::randomUUID); // day 1: still a child
        assertTrue(child.isChild(s.day));
        s.freeBedrooms = 1;
        Settlement.DayReport report = s.step(GOODS, JOBS, UUID::randomUUID); // day 2: grown
        assertFalse(child.isChild(s.day));
        assertTrue(child.ownsBedroom);
        assertEquals(0, s.freeBedrooms, "the grown child took the room before any newcomer");
        assertEquals(Optional.empty(), report.newcomer());
        assertNotEquals(Optional.of(child.id), report.migrant());
    }

    @Test
    void aGrownChildWithNoRoomIsTheNextToMoveOut() {
        Settlement s = town();
        Townsperson child = s.bear(UUID.randomUUID(), 1);
        Settlement.DayReport report = s.step(GOODS, JOBS, UUID::randomUUID); // day 1: grown, no free bedroom
        assertTrue(child.livesAtHome(s.day));
        assertEquals(Optional.of(child.id), report.migrant());
    }
}
