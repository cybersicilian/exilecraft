package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DistrictYieldTest {
    private static final String LOG = "minecraft:oak_log";

    @Test
    void anUnloadedWoodlotNeverYieldsMoreThanItsTrees() {
        DistrictYield.Tally lot = new DistrictYield.Tally(false);
        lot.record(3, Map.of(LOG, 15L));            // three trees felled, five logs each
        lot.standing(5);
        lot.close(true);
        long trees = 0, logs = 0;
        for (int day = 0; day < 10; day++) {
            long got = lot.close(false).getOrDefault(LOG, 0L);
            logs += got;
            trees += got / 5;
        }
        assertEquals(25, logs);
        assertTrue(trees <= 5, "felled " + trees + " of five trees");
        assertEquals(0, lot.left());
    }

    @Test
    void aFieldHoldsTheSameEachDay() {
        DistrictYield.Tally field = new DistrictYield.Tally(true);
        field.record(10, Map.of("minecraft:wheat", 10L));
        field.standing(25);
        field.close(true);
        for (int day = 0; day < 5; day++) assertEquals(10L, field.close(false).get("minecraft:wheat"));
    }

    @Test
    void aLoadedDayWithNoWorkKeepsTheRate() {
        DistrictYield.Tally pit = new DistrictYield.Tally(false);
        pit.record(4, Map.of("minecraft:cobblestone", 4L));
        pit.standing(100);
        pit.close(true);
        assertEquals(Map.of(), pit.close(true));
        assertEquals(4, pit.rate());
        assertEquals(Map.of("minecraft:cobblestone", 4L), pit.close(false));
    }

    @Test
    void aDistrictNeverWorkedGivesNothing() {
        DistrictYield.Tally idle = new DistrictYield.Tally(false);
        idle.standing(50);
        assertEquals(Map.of(), idle.close(false));
    }
}
