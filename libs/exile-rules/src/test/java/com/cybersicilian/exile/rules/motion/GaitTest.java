package com.cybersicilian.exile.rules.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.wild.Herd;
import org.junit.jupiter.api.Test;

class GaitTest {
    @Test
    void biggerBodiesTurnSlower() {
        assertEquals(36, Gait.turnRate(0.4, false), 0.5);   // rat
        assertEquals(24, Gait.turnRate(0.9, false), 0.5);   // cow
        assertEquals(18, Gait.turnRate(1.4, false), 0.5);   // horse
        assertEquals(14, Gait.turnRate(1.95, false), 0.5);  // ravager
        assertEquals(8, Gait.turnRate(6, false), 1e-6);     // nothing slower
        assertTrue(Gait.turnRate(0.6, false) < 90);         // never vanilla's snap at a walk
    }

    @Test
    void aChaserTurnsTwiceAsFastUpToVanilla() {
        assertEquals(2 * Gait.turnRate(0.9, false), Gait.turnRate(0.9, true), 1e-4);
        assertEquals(90, Gait.turnRate(0.1, true), 1e-6);
    }

    @Test
    void paceFallsAsItFacesAway() {
        assertEquals(1, Gait.heading(0, false), 1e-9);
        assertEquals(0.5, Gait.heading(60, false), 1e-9);
        assertEquals(Gait.CREEP, Gait.heading(120, false), 1e-9);
        assertEquals(Gait.heading(-45, false), Gait.heading(45, false), 1e-9);
        assertEquals(Gait.heading(30, false), Gait.heading(390, false), 1e-9);
        assertEquals(Gait.CHASE_CREEP, Gait.heading(170, true), 1e-9);
    }

    @Test
    void paceGathersSlowlyAndShedsFaster() {
        double pace = 0;
        int ticks = 0;
        while (pace < 1) {
            pace = Gait.ease(pace, 1);
            ticks++;
        }
        assertEquals(5, ticks);
        assertEquals(1 - Gait.SHED, Gait.ease(1, 0), 1e-9);
        assertEquals(0.5, Gait.ease(0.45, 0.5), 1e-9); // never overshoots
    }

    @Test
    void itEasesDownAsItArrives() {
        assertEquals(1, Gait.arrival(Double.NaN), 1e-9);
        assertEquals(1, Gait.arrival(3), 1e-9);
        assertEquals(0.5, Gait.arrival(0.75), 1e-9);
        assertEquals(Gait.LAST_STEP, Gait.arrival(0), 1e-9);
    }

    @Test
    void herdsKeepTogetherAndRestOutsideTheirHours() {
        assertTrue(Herd.drifted(9, 3));
        assertTrue(!Herd.drifted(9, 0));
        assertTrue(!Herd.drifted(5, 3));
        assertEquals(Herd.GRAZE_STEP, Herd.step(2));
        assertEquals(Herd.ROAM_STEP, Herd.step(0));
        assertTrue(Herd.resting(true, false));
        assertTrue(Herd.resting(false, true));
        assertTrue(!Herd.resting(false, false));
        assertTrue(Herd.stirs(0) && !Herd.stirs(1));
    }
}
