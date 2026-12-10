package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.belt.Lumen;
import org.junit.jupiter.api.Test;

/** The Lumen (#2419): reach and turns, the beam that lights it, its 2-second warning, and the sprint it carries at. */
class LumenTest {
    @Test
    void eachTurnCostsAQuarterOfWhatIsLeft() {
        assertEquals(24, Lumen.afterTurn(32));
        assertEquals(18, Lumen.afterTurn(24));
        assertEquals(15, Lumen.afterTurn(20));
        assertEquals(0, Lumen.afterTurn(1));
        assertEquals(0, Lumen.afterTurn(0));
    }

    @Test
    void theShotLandingNowLightsIt() {
        assertTrue(Lumen.lit(10, 10, 100));
        assertTrue(Lumen.lit(11, 10, 1024));
        assertFalse(Lumen.lit(12, 10, 1024)); // stale
        assertFalse(Lumen.lit(10, 10, 99)); // short of 200 kW
        assertFalse(Lumen.lit(10, -1, 1024)); // never
    }

    @Test
    void aLostBeamFlickersTwoSecondsThenGoesOut() {
        assertEquals(Lumen.Phase.LIT, Lumen.phase(true, 100, 100));
        assertEquals(Lumen.Phase.FLICKER, Lumen.phase(false, 101, 100));
        assertEquals(Lumen.Phase.FLICKER, Lumen.phase(false, 139, 100));
        assertEquals(Lumen.Phase.OUT, Lumen.phase(false, 140, 100));
        assertEquals(Lumen.Phase.OUT, Lumen.phase(false, 5, -1));
    }

    @Test
    void cargoSprintsAndStopsAtItsEnd() {
        assertEquals(2.8, Lumen.at(0, 0, 10, 32, false), 1e-9);
        assertEquals(32, Lumen.at(30, 0, 100, 32, false), 1e-9);
        assertEquals(7.2, Lumen.at(10, 0, 10, 32, true), 1e-9);
        assertEquals(0, Lumen.at(1, 0, 100, 32, true), 1e-9);
        assertTrue(Lumen.arrived(32, 32, false));
        assertFalse(Lumen.arrived(31.9, 32, false));
        assertTrue(Lumen.arrived(0, 32, true));
    }
}
