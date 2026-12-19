package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ZonesTest {
    @Test
    void aClosedColumnIsMidnightWaterAtEveryHeight() {
        for (int y = Fathom.FLOOR; y <= Fathom.TOP; y += 16) {
            assertEquals(Zones.Zone.MIDNIGHT, Zones.at(0, -300, y));
            assertEquals(Zones.Zone.MIDNIGHT, Zones.at(Zones.OPEN - 0.01, -300, y));
        }
    }

    @Test
    void anUnknownFloorIsMidnightWater() {
        assertEquals(Zones.Zone.MIDNIGHT, Zones.at(1, Double.NaN, -300));
    }

    @Test
    void thePlainReachesALittleAboveItsFloorAndNoHigher() {
        double floor = Abyss.DEFAULT.plain();
        assertEquals(Zones.Zone.PLAIN, Zones.at(1, floor, (int) floor - 8));
        assertEquals(Zones.Zone.PLAIN, Zones.at(1, floor, (int) floor + Zones.FLOOR_REACH));
        assertEquals(Zones.Zone.MIDNIGHT, Zones.at(1, floor, (int) floor + Zones.FLOOR_REACH + 1));
        assertEquals(Zones.Zone.MIDNIGHT, Zones.at(1, floor, Fathom.CROSS_DOWN));
    }

    @Test
    void aFloorCutBelowThePlainsDeepestRollIsTrench() {
        Abyss a = Abyss.DEFAULT;
        // The plain never rolls as deep as the trench line, so a plain is never called a trench.
        assertTrue(a.plain() - a.relief() > Zones.HADAL, "the plain's deepest roll is under the trench line");
        assertEquals(Zones.Zone.PLAIN, Zones.at(1, a.plain() - a.relief(), (int) (a.plain() - a.relief())));
        assertEquals(Zones.Zone.TRENCH, Zones.at(1, Zones.HADAL - 1, Zones.HADAL));
        assertEquals(Zones.Zone.TRENCH, Zones.at(1, a.bottom(), (int) a.bottom() + 10));
    }

    @Test
    void everyZoneNamesItsOwnBiome() {
        assertEquals(3, java.util.Arrays.stream(Zones.Zone.values()).map(z -> z.biome).distinct().count());
    }
}
