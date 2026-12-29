package com.cybersicilian.exile_core.progress;

import static com.cybersicilian.exile_core.progress.StockTrial.Result.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.body.Radiation;
import org.junit.jupiter.api.Test;

final class StockTrialTest {
    @Test void directShipmentConveyorAndBufferedRouteAllCount() {
        for (int delay : new int[]{0, 1, 80}) {
            var trial = new StockTrial(8, 2, false);
            if (delay > 0) assertEquals(DRAWN, trial.observe(7, 2));
            for (int i = 1; i < delay; i++) assertEquals(WAIT, trial.observe(8, 2));
            assertEquals(DELIVERED, trial.observe(delay > 0 ? 8 : 7, 3));
        }
    }

    @Test void earlierReceiptOrMissingStoreDoesNotCount() {
        var trial = new StockTrial(4, 2, false);
        assertEquals(WAIT, trial.observe(4, 3));
        assertEquals(DRAWN, trial.observe(3, 3));
        assertEquals(WAIT, trial.observe(3, 3));
        assertEquals(INVALID, trial.observe(3, -1));
    }

    @Test void steadySupplyAtAnySetPoint() {
        for (long target : new long[]{1, 23, 64 * 27}) {
            var trial = new StockTrial(target, target, true);
            for (int i = 0; i < 10; i++) assertEquals(WAIT, trial.observe(target, target));
            assertEquals(DRAWN, trial.observe(0, 0));
            assertEquals(WAIT, trial.observe(target, target));
            assertEquals(WAIT, trial.observe(0, 0));
            for (int i = 0; i < 4; i++) assertEquals(WAIT, trial.observe(target, target));
            assertEquals(REGULATED, trial.observe(target, target));
        }
    }

    @Test void overshootFailsEvenAfterTheDraw() {
        var trial = new StockTrial(7, 7, true);
        assertEquals(DRAWN, trial.observe(4, 4));
        assertEquals(OVERFLOW, trial.observe(8, 8));
    }

    @Test void equivalentBarriersAtDifferentDistances() {
        for (double d2 : new double[]{1, 8, 100}) {
            double exposed = Radiation.dose(0.03, d2, 0, 0);
            assertFalse(Radiation.shielded(exposed, exposed));
            assertFalse(Radiation.shielded(exposed, Radiation.dose(0.03, d2, 2, 0)));
            assertTrue(Radiation.shielded(exposed, Radiation.dose(0.03, d2, 3, 0)));
            assertTrue(Radiation.shielded(exposed, Radiation.dose(0.03, d2, 0, 1)));
            assertTrue(Radiation.shielded(exposed, Radiation.dose(0.03, d2, 2, 1)));
        }
        assertFalse(Radiation.shielded(0, 0));
    }
}
