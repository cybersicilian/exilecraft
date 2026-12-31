package com.cybersicilian.exile.rules.wiring;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ChargeRequestTest {
    private final ChargeRequest request = new ChargeRequest();

    private boolean step(long tick, int percent, int delay, int lead) {
        return request.update(new ChargeSignal(percent, 100, 1), tick, 20, 80, delay, lead);
    }

    @Test void startsAtLowReleasesAtHighAndForgetsMissingInputs() {
        assertFalse(step(0, 21, 0, 0));
        assertTrue(step(5, 20, 0, 0));
        assertTrue(step(10, 79, 0, 0));
        assertFalse(step(15, 80, 0, 0));
        assertTrue(step(20, 0, 0, 0));
        assertFalse(request.update(ChargeSignal.NONE, 25, 20, 80, 0, 0));
        assertFalse(step(30, 40, 0, 0));
    }

    @Test void delayRequiresContinuousLowAndResetsOnLostInput() {
        assertFalse(step(0, 10, 20, 0));
        assertFalse(step(15, 21, 20, 0));
        assertFalse(step(20, 10, 20, 0));
        assertFalse(step(35, 10, 20, 0));
        assertTrue(step(40, 10, 20, 0));
        assertFalse(step(100, 50, 20, 0));
    }

    @Test void forecastUsesDrainAndNeverOverridesUpperCutoff() {
        assertFalse(step(0, 85, 0, 300));
        assertFalse(step(20, 80, 0, 300));
        assertTrue(step(40, 75, 0, 300));
        assertFalse(step(45, 80, 0, 300));
        assertFalse(step(60, 82, 0, 300));
        assertFalse(step(80, 79, 0, 300));
    }
}
