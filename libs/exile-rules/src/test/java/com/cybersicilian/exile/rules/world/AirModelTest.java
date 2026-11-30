package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AirModelTest {
    private static final AirModel.Params NO_DECAY = new AirModel.Params(0, 30, 0.2, 0);
    private static final AirModel.Params DECAY = new AirModel.Params(600, 30, 0.2, 0);
    private static final long ORIGIN = AirModel.key(0, 0);

    @Test
    void keyRoundTripsNegativeCoordinates() {
        long k = AirModel.key(-3, 7);
        assertEquals(-3, AirModel.x(k));
        assertEquals(7, AirModel.z(k));
    }

    @Test
    void emissionAddsAndSpreadsToTheFourNeighbours() {
        Map<Long, Double> out = AirModel.step(Map.of(), Map.of(ORIGIN, 100.0), NO_DECAY);
        assertEquals(80.0, out.get(ORIGIN), 1e-9);
        for (long n : new long[]{AirModel.key(1, 0), AirModel.key(-1, 0), AirModel.key(0, 1), AirModel.key(0, -1)}) {
            assertEquals(5.0, out.get(n), 1e-9);
        }
        assertNull(out.get(AirModel.key(1, 1)), "diagonals get nothing in one step");
    }

    @Test
    void spreadConservesTheTotalWhenThereIsNoDecay() {
        Map<Long, Double> air = Map.of(ORIGIN, 100.0, AirModel.key(2, 2), 40.0);
        for (int i = 0; i < 25; i++) air = AirModel.step(air, Map.of(), NO_DECAY);
        assertEquals(140.0, AirModel.total(air), 1e-6);
    }

    @Test
    void decayHalvesAfterOneHalfLife() {
        AirModel.Params p = new AirModel.Params(600, 30, 0, 0);
        Map<Long, Double> air = Map.of(ORIGIN, 100.0);
        for (int i = 0; i < 20; i++) air = AirModel.step(air, Map.of(), p);
        assertEquals(50.0, air.get(ORIGIN), 1e-6, "twenty 30 s steps is one 600 s half-life");
        assertEquals(Math.pow(0.5, 0.05), DECAY.retained(), 1e-12);
    }

    @Test
    void noHalfLifeMeansNoDecay() {
        assertEquals(1.0, NO_DECAY.retained());
    }

    @Test
    void emissionPerMinuteBecomesPerStep() {
        assertEquals(3.0, NO_DECAY.perStep(6.0), 1e-12, "a 30 s step is half a minute");
    }

    @Test
    void scrubbingLowersAirAndNeverGoesBelowZero() {
        Map<Long, Double> air = AirModel.step(Map.of(ORIGIN, 10.0), Map.of(ORIGIN, -4.0), new AirModel.Params(0, 30, 0, 0));
        assertEquals(6.0, air.get(ORIGIN), 1e-9);
        air = AirModel.step(air, Map.of(ORIGIN, -1000.0), NO_DECAY);
        assertTrue(air.isEmpty(), "scrubbed to zero leaves no cell");
        assertTrue(AirModel.step(Map.of(), Map.of(ORIGIN, -5.0), NO_DECAY).isEmpty(), "scrubbing clean air does nothing");
    }

    @Test
    void smallCellsArePruned() {
        Map<Long, Double> out = AirModel.step(Map.of(ORIGIN, 1.0), Map.of(), new AirModel.Params(0, 30, 0.2, 0.1));
        assertEquals(1, out.size(), "0.05 in each neighbour is under the prune threshold");
        assertEquals(0.8, out.get(ORIGIN), 1e-9);
    }

    @Test
    void inputsAreNotModified() {
        Map<Long, Double> air = new HashMap<>(Map.of(ORIGIN, 10.0));
        Map<Long, Double> emit = new HashMap<>(Map.of(ORIGIN, 5.0));
        AirModel.step(air, emit, DECAY);
        assertEquals(Map.of(ORIGIN, 10.0), air);
        assertEquals(Map.of(ORIGIN, 5.0), emit);
    }

    @Test
    void meanCountsEmptyCellsAsClean() {
        Map<Long, Double> air = Map.of(ORIGIN, 9.0);
        assertEquals(9.0, AirModel.mean(air, 0, 0, 0));
        assertEquals(1.0, AirModel.mean(air, 0, 0, 1), 1e-9);
        assertEquals(0.0, AirModel.mean(air, 5, 5, 1));
    }
}
