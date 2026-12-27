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
    @Test void onlyDocumentedWaterBreathersQualify() {
        assertTrue(WaterBreathers.eligible("tidekin"));
        assertFalse(WaterBreathers.eligible("mantlefolk"));
        assertFalse(WaterBreathers.eligible("human"));
        assertFalse(WaterBreathers.eligible(null));
    }
}
