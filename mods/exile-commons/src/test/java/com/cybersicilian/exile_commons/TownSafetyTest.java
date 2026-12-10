package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A town's safety after a raid or a death settles back toward its rest over days (#2937). */
class TownSafetyTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final Map<String, Profession> JOBS = Profession.defaults();
    /** What a lost invasion takes off (exile-legends' InvasionPlan.SAFETY_LOST). */
    private static final double LOST_RAID = 15;

    private static Settlement town() {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 1000);
        s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.rooms.put(RoomType.KITCHEN, 2);
        s.market.setStock("meals", 500);
        s.market.setStock("grain", 500);
        return s;
    }

    @Test
    void aLostRaidWearsOffOverDays() {
        Settlement s = town();
        s.safety = Math.max(0, s.safety - LOST_RAID);
        assertEquals(Settlement.SAFETY_BASE - LOST_RAID, s.safety, 1e-9);
        s.step(GOODS, JOBS, UUID::randomUUID);
        assertEquals(Settlement.SAFETY_BASE - LOST_RAID + Settlement.SAFETY_SETTLE, s.safety, 1e-9, "a day later it feels a little safer");
        for (int d = 0; d < 30; d++) s.step(GOODS, JOBS, UUID::randomUUID);
        assertEquals(Settlement.SAFETY_BASE, s.safety, 1e-9, "a month on, the raid is forgotten, and safety stops at its rest");
    }

    @Test
    void aWonRaidsConfidenceFadesToo() {
        Settlement s = town();
        s.safety = 80;
        s.settleSafety();
        assertEquals(80 - Settlement.SAFETY_SETTLE, s.safety, 1e-9);
        for (int d = 0; d < 40; d++) s.settleSafety();
        assertEquals(Settlement.SAFETY_BASE, s.safety, 1e-9);
    }

    @Test
    void aDeathInTownTakesALittleOff() {
        Settlement s = town();
        s.mourn();
        assertEquals(Settlement.SAFETY_BASE - Settlement.SAFETY_PER_DEATH, s.safety, 1e-9);
        assertTrue(Settlement.SAFETY_PER_DEATH < LOST_RAID, "a death weighs less than a lost raid");
        s.safety = 1;
        s.mourn();
        assertEquals(0, s.safety, 1e-9, "safety never goes below 0");
    }
}
