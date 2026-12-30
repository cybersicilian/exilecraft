package com.cybersicilian.exile_commons.world;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FreightViewTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
    private static final Set<UUID> ROSTER = Set.of(A, B);
    private static final FreightView.Passage TRIP = new FreightView.Passage(A, B, 0, 2000);

    private static Map<String,Object> crossing(Object from, Object left, Object arrives) {
        return Map.of("from", from, "to", B.toString(), "left", left, "arrives", arrives);
    }

    @Test void aRealCrossingHasTheSameMapCoordinatesOnEitherTransport() {
        var row = crossing(A.toString(), 0.0, 2000L);
        var trips = FreightView.read(List.of(row, row), 100, ROSTER);
        assertEquals(List.of(TRIP), trips);
        var c = new Caravans.Caravan(7, A, B, "ore", 1, 0, 2000);
        assertEquals(trips, FreightView.fromTraffic(new Caravans.Traffic(true, List.of(c))));
        assertFalse(TRIP.underway(-1));
        assertEquals(0.5, TRIP.progress(1000));
        assertFalse(TRIP.underway(2000));
    }

    @Test void noCrossingForOldAdaptersUnknownTownsOrInvalidTimes() {
        var valid = crossing(A.toString(), 0, 2000);
        assertTrue(FreightView.read(null, 100, ROSTER).isEmpty());
        assertTrue(FreightView.read(List.of(valid), 100, Set.of(B)).isEmpty());
        for (var bad : List.of(crossing(B.toString(), 0, 2000), crossing("invalid", 0, 2000),
                crossing(A.toString(), 101, 2000), crossing(A.toString(), 0, 100),
                crossing(A.toString(), -1, 2000), crossing(A.toString(), 0, 100.5),
                crossing(A.toString(), 0, Double.NaN), Map.of("paid", 5))) {
            assertTrue(FreightView.read(List.of(valid, bad), 100, ROSTER).isEmpty());
        }
    }

    @Test void noCarryoverAfterRollbackStaleReportOrClockChange() {
        var report = new FreightView.Report(60, 1000, List.of(TRIP));
        assertEquals(List.of(TRIP), report.visible(60, 1065));
        assertTrue(report.visible(59, 1000).isEmpty());
        assertTrue(report.visible(61, 1000).isEmpty());
        assertTrue(report.visible(60, 999).isEmpty());
        assertTrue(report.visible(60, 1066).isEmpty());
    }
}
