package com.cybersicilian.exile.rules.sea;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class HoldSiteTest {
    @Test void stableAndSeeded() {
        var a = HoldSite.choose(42, (x, z) -> -300).orElseThrow();
        assertEquals(a, HoldSite.choose(42, (x, z) -> -300).orElseThrow());
        assertNotEquals(a, HoldSite.choose(43, (x, z) -> -300).orElseThrow());
        assertEquals(8, Math.floorMod(a.x(), 16));
        assertEquals(8, Math.floorMod(a.z(), 16));
    }
    @Test void rejectsClosedSteepAndMissingTerrain() {
        assertTrue(HoldSite.choose(1, (x, z) -> Double.NaN).isEmpty());
        assertTrue(HoldSite.choose(1, (x, z) -> 0).isEmpty());
        assertTrue(HoldSite.choose(1, (x, z) -> Math.floorMod(x, 256) == 8 ? -300 : -500).isEmpty());
        assertTrue(HoldSite.choose(1, (x, z) -> -300).isPresent());
    }
    @Test void oneViableCandidateWinsForAnySurveyOrder() {
        HoldSite.Site target = HoldSite.choose(42, (x, z) -> -300).orElseThrow();
        HoldSite.Floor oneBasin = (x, z) -> Math.abs(x - target.x()) <= HoldSite.FOOTPRINT
                && Math.abs(z - target.z()) <= HoldSite.FOOTPRINT ? -300 : Double.NaN;
        for (long seed : new long[] {0, 1, 42, -1, Long.MAX_VALUE}) {
            assertEquals(target, HoldSite.choose(seed, oneBasin).orElseThrow());
        }
        HoldReservation.set(target);
        try {
            assertTrue(HoldReservation.near(target.x(), target.z(), 160));
            assertFalse(HoldReservation.near(target.x() + 161, target.z(), 160));
        } finally { HoldReservation.clear(); }
        assertTrue(HoldReservation.site().isEmpty());
    }
    @Test void rejectsOpposingEdgesThatExceedTheOverallSlopeLimit() {
        assertTrue(HoldSite.choose(1, (x, z) -> {
            int local = Math.floorMod(x - 8, HoldSite.SPACING);
            return local == HoldSite.FOOTPRINT ? -288 : local == HoldSite.SPACING - HoldSite.FOOTPRINT ? -312 : -300;
        }).isEmpty());
    }
    @Test void onlyDocumentedWaterBreathersQualify() {
        assertTrue(WaterBreathers.eligible("tidekin"));
        assertFalse(WaterBreathers.eligible("mantlefolk"));
        assertFalse(WaterBreathers.eligible("human"));
        assertFalse(WaterBreathers.eligible(null));
    }
}
