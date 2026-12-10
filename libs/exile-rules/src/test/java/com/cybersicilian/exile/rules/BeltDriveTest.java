package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile.rules.belt.BeltDrive;
import org.junit.jupiter.api.Test;

/**
 * The drive pulley (#2383): the signal sets speed up to the body's cap; the draw is the motor's less its loss. The beam
 * face (#2386) runs on the shot landing now.
 */
class BeltDriveTest {
    @Test
    void signalScalesToTheBodysCap() {
        assertEquals(0, BeltDrive.rpm(BeltBody.KELP, true, 0));
        assertEquals(64, BeltDrive.rpm(BeltBody.KELP, true, 15));
        assertEquals(119, BeltDrive.rpm(BeltBody.STEEL_MESH, true, 7)); // 119.47 rounds down
        assertEquals(256, BeltDrive.rpm(BeltBody.STEEL_MESH, true, 99));
        assertEquals(128, BeltDrive.rpm(BeltBody.BRASS_LACED, false, 0));
    }

    @Test
    void drawIsTheMotorsLessItsLoss() {
        assertEquals(81.6, BeltDrive.drawPerTick(256), 1e-9);
        assertEquals(20.4, BeltDrive.drawPerTick(64), 1e-9);
        assertEquals(0, BeltDrive.drawPerTick(0), 1e-9);
        int sum = 0;
        for (long t = 0; t < 100; t++) sum += BeltDrive.drawAt(64, t);
        assertEquals(2040, sum, 1); // the exact 20.4 a tick, within float rounding
        assertEquals(0, BeltDrive.drawAt(0, 5));
    }

    @Test
    void engineSetpointIsTheShareOf256() {
        assertEquals(0, BeltDrive.setpoint(0));
        assertEquals(15, BeltDrive.setpoint(256));
        assertEquals(8, BeltDrive.setpoint(128)); // 7.5 rounds up
        assertEquals(4, BeltDrive.setpoint(64));
        assertEquals(1, BeltDrive.setpoint(4));
        assertEquals(81.6, BeltDrive.fullDraw(), 1e-9);
    }

    @Test
    void beamFaceRunsOnlyOnAFreshShotThatCoversIt() {
        assertEquals(100, BeltDrive.beamDrawPerTick(256), 1e-9);
        assertEquals(25, BeltDrive.beamDrawPerTick(64), 1e-9);
        assertEquals(100, BeltDrive.beamFullDraw(), 1e-9);
        assertTrue(BeltDrive.beamRuns(256, 10, 10, 100));
        assertTrue(BeltDrive.beamRuns(256, 11, 10, 1024)); // the laser ticked first last tick
        assertFalse(BeltDrive.beamRuns(256, 12, 10, 1024)); // the beam stopped: nothing stored
        assertFalse(BeltDrive.beamRuns(256, 10, 10, 99)); // too weak for full speed
        assertTrue(BeltDrive.beamRuns(64, 10, 10, 25)); // but enough for a kelp belt
        assertFalse(BeltDrive.beamRuns(0, 10, 10, 1024));
        assertFalse(BeltDrive.beamRuns(256, 10, -1, 1024));
    }

    @Test
    void bufferTakesOnlyItsRoom() {
        assertEquals(200, BeltDrive.accept(0, 10_000));
        assertEquals(50, BeltDrive.accept(150, 80));
        assertEquals(0, BeltDrive.accept(200, 80));
    }
}
