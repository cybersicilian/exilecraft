package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoadElites.EliteSpec;
import com.cybersicilian.exile.rules.RoadElites.PatrolTracker;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RoadElitesTest {
    @Test
    void placesOneElitePerRegionOnRoadAtNightAndNoneByDay() {
        PatrolTracker tracker = new PatrolTracker();
        long regionA = 101L, regionB = 102L;

        // Day -> empty; off road -> empty; Act 1 -> empty
        assertTrue(tracker.tryPlace(regionA, 3, false, true, 1L, "Hollowed Outrider").isEmpty());
        assertTrue(tracker.tryPlace(regionA, 3, true, false, 1L, "Hollowed Outrider").isEmpty());
        assertTrue(tracker.tryPlace(regionA, 1, true, true, 1L, "Hollowed Outrider").isEmpty());

        // Night on road in Act 3 -> spawns one at Act 3 band floor (200)
        Optional<EliteSpec> placedA = tracker.tryPlace(regionA, 3, true, true, 1L, "Hollowed Outrider");
        assertTrue(placedA.isPresent());
        assertEquals(200, placedA.get().level());
        assertTrue(placedA.get().bountyCopper() > 0);
        assertTrue(tracker.isActive(regionA));

        // Second attempt in the same region on the same night -> empty
        assertTrue(tracker.tryPlace(regionA, 3, true, true, 1L, "Hollowed Outrider").isEmpty());

        // Separate region on the same night -> places one of its own
        Optional<EliteSpec> placedB = tracker.tryPlace(regionB, 5, true, true, 1L, "Hollowed Outrider");
        assertTrue(placedB.isPresent());
        assertEquals(360, placedB.get().level());
    }

    @Test
    void killPaysBountyOncePerNightAndResetsNextNight() {
        PatrolTracker tracker = new PatrolTracker();
        long region = 77L;

        Optional<EliteSpec> spec = tracker.tryPlace(region, 4, true, true, 10L, "Hollowed Outrider");
        assertTrue(spec.isPresent());

        long paid = tracker.recordKill(region, 4, 10L);
        assertEquals(RoadElites.bountyForAct(4), paid);
        assertTrue(paid > 0);
        assertFalse(tracker.isActive(region));
        assertTrue(tracker.isCleared(region));

        // Duplicate kill or re-spawn on same night pays/places nothing
        assertEquals(0L, tracker.recordKill(region, 4, 10L));
        assertTrue(tracker.tryPlace(region, 4, true, true, 10L, "Hollowed Outrider").isEmpty());

        // Next night allows a new patrol
        assertTrue(tracker.tryPlace(region, 4, true, true, 11L, "Hollowed Outrider").isPresent());
    }
}
