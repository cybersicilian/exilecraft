package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AirEvolutionTest {
    @Test
    void halfAtTheHalfTotalAndSaturating() {
        assertEquals(0.0, AirEvolution.of(0, 20000));
        assertEquals(0.5, AirEvolution.of(20000, 20000), 1e-12);
        assertEquals(0.75, AirEvolution.of(40000, 20000), 1e-12);
        assertTrue(AirEvolution.of(1e9, 20000) <= 1.0);
        assertEquals(0.0, AirEvolution.of(5000, 0), "no half: off");
    }

    @Test
    void risesWithTheTotalAndNeverFalls() {
        double last = 0;
        for (double t = 0; t <= 100000; t += 2500) {
            double e = AirEvolution.of(t, 20000);
            assertTrue(e >= last);
            last = e;
        }
    }

    @Test
    void onlyPositiveNetEmissionCounts() {
        assertEquals(5.0, AirEvolution.emitted(Map.of(1L, 3.0, 2L, 2.0, 3L, -4.0)), 1e-12);
        assertEquals(0.0, AirEvolution.emitted(Map.of()));
    }
}
