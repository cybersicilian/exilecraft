package com.cybersicilian.exile.rules.hunt;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HuntTallyTest {
    @Test
    void everyFiftiethKillEarnsATrophy() {
        assertFalse(HuntTally.earnsTrophy(0));
        assertFalse(HuntTally.earnsTrophy(1));
        assertFalse(HuntTally.earnsTrophy(49));
        assertTrue(HuntTally.earnsTrophy(50));
        assertFalse(HuntTally.earnsTrophy(51));
        assertTrue(HuntTally.earnsTrophy(100));
        assertTrue(HuntTally.earnsTrophy(150));
        assertFalse(HuntTally.earnsTrophy(-50));
    }

    @Test
    void killsOfOneSpeciesDoNotCountForAnother() {
        HuntTally t = new HuntTally();
        int earned = 0;
        for (int i = 0; i < 49; i++) assertFalse(t.addAndEarns("minecraft:zombie"));
        for (int i = 0; i < 60; i++) if (t.addAndEarns("minecraft:skeleton")) earned++;
        assertEquals(1, earned, "the 50th skeleton earns one trophy");
        assertTrue(t.addAndEarns("minecraft:zombie"), "the 50th zombie earns its own");
        assertEquals(50, t.count("minecraft:zombie"));
        assertEquals(60, t.count("minecraft:skeleton"));
        assertEquals(40, t.toNext("minecraft:skeleton"));
        assertEquals(50, t.toNext("minecraft:creeper"));
    }

    @Test
    void savedCountsCarryOver() {
        HuntTally t = HuntTally.of(Map.of("minecraft:spider", 99, "minecraft:bat", 0));
        assertTrue(t.addAndEarns("minecraft:spider"), "the 100th after a reload still counts");
        assertEquals(Map.of("minecraft:spider", 100), t.counts(), "empty counts are dropped");
    }
}
