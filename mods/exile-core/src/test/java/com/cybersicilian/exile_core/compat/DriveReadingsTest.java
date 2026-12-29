package com.cybersicilian.exile_core.compat;

import static com.cybersicilian.exile_core.compat.DriveReadings.Reading.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class DriveReadingsTest {
    record Sample(float exile$stress, float exile$capacity, float exile$speed, boolean exile$overloaded)
            implements DriveReadings {}

    @Test void overloadTakesPrecedenceOverIdleAndDirection() {
        for (boolean clutch : new boolean[]{false, true}) {
            for (boolean open : new boolean[]{false, true}) {
                assertEquals(OVERLOADED, new Sample(130, 120, 0, true).exile$reading(clutch, open));
                assertEquals(IDLE, new Sample(0, 0, 0, false).exile$reading(clutch, open));
            }
        }
    }

    @Test void installedClutchDeterminesThePermittedDirection() {
        for (float rpm : new float[]{-32, 32}) {
            var part = new Sample(90, 120, rpm, false);
            assertEquals(BLOCKED, part.exile$reading(true, true));
            assertEquals(PASSING, part.exile$reading(true, false));
            assertEquals(RESERVE, part.exile$reading(false, false));
        }
    }

    @Test void spareLoadDoesNotRoundUpOrShowNegativeCapacity() {
        assertEquals(29, new Sample(90.1F, 120, 32, false).exile$spare());
        assertEquals(0, new Sample(121, 120, 32, false).exile$spare());
        assertEquals(0, new Sample(121, 121, 32, false).exile$spare());
    }
}
