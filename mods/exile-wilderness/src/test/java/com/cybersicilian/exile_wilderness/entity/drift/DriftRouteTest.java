package com.cybersicilian.exile_wilderness.entity.drift;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DriftRouteTest {
    @Test void boundedRoundTripAndBlockedMovement() {
        var home = new DriftRoute.Point(0, -150, 0);
        var stop = new DriftRoute.Point(3, -150, 4);
        var state = new DriftRoute.State(home, stop, home, DriftRoute.Phase.HOME);
        state = DriftRoute.depart(state);
        assertEquals(state, DriftRoute.advance(state, false));
        while (state.phase() == DriftRoute.Phase.OUTBOUND) {
            var next = DriftRoute.advance(state, true);
            assertTrue(state.position().distance(next.position()) <= DriftRoute.MAX_STEP + 1e-9);
            state = next;
        }
        assertEquals(stop, state.position());
        state = DriftRoute.returnHome(state);
        while (state.phase() == DriftRoute.Phase.RETURNING) state = DriftRoute.advance(state, true);
        assertEquals(home, state.position());
    }

    @Test void rejectsInvalidRestoredState() {
        var home = new DriftRoute.Point(0, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> new DriftRoute.State(home,
                new DriftRoute.Point(257, 0, 0), home, DriftRoute.Phase.HOME));
        assertThrows(IllegalArgumentException.class, () -> new DriftRoute.State(home,
                home, new DriftRoute.Point(Double.NaN, 0, 0), DriftRoute.Phase.HOME));
    }
}
