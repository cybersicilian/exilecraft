package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Festivals;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A town's festival (#1181): who can hold one, how often the bell calls it, and what it lifts. */
class FestivalsTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();

    private static Settlement town(int people) {
        Settlement s = new Settlement(UUID.randomUUID(), "Feast Test", 1_000);
        for (int i = 0; i < people; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        return s;
    }

    @Test
    void aFedTownWithATavernHoldsOne() {
        Settlement s = town(4);
        assertFalse(Festivals.canHold(s, GOODS), "no food, no tavern");
        s.market.setStock("meals", 100);
        assertTrue(s.fed(GOODS));
        assertFalse(Festivals.canHold(s, GOODS), "fed, but nowhere to feast");
        s.rooms.put(RoomType.TAVERN, 1);
        assertTrue(Festivals.canHold(s, GOODS));
        s.rooms.clear();
        s.rooms.put(RoomType.FEAST_HALL, 1);
        assertTrue(Festivals.canHold(s, GOODS), "a feast hall serves as well as a tavern");
        s.market.setStock("meals", 0);
        assertFalse(Festivals.canHold(s, GOODS), "a hungry town doesn't feast");
    }

    @Test
    void theBellRestsAWeek() {
        assertTrue(Festivals.bellReady(null, 3));
        assertFalse(Festivals.bellReady(10L, 10 + Festivals.BELL_REST_DAYS - 1));
        assertTrue(Festivals.bellReady(10L, 10 + Festivals.BELL_REST_DAYS));
        assertTrue(Festivals.festive(10L, 10));
        assertTrue(Festivals.festive(10L, 11));
        assertFalse(Festivals.festive(10L, 12));
        assertFalse(Festivals.festive(null, 12));
    }

    @Test
    void itLiftsCommunityUpToTheTop() {
        Settlement s = town(1);
        s.community = 50;
        Festivals.lift(s);
        assertEquals(50 + Festivals.LIFT, s.community);
        s.community = 95;
        Festivals.lift(s);
        assertEquals(100, s.community);
    }
}
