package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.DampExposure.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class DampExposureTest {
    @Test void onlyClosedDampRooms() {
        var wet = new RoomClimate.Reading(20, 0.651);
        assertTrue(active(true, wet));
        assertFalse(active(false, wet));
        assertFalse(active(true, new RoomClimate.Reading(20, 0.65)));
        assertFalse(active(true, new RoomClimate.Reading(20, 0.2)));
    }

    @Test void waterAndHeatDriveTheSameBandAsTheRoomPanel() {
        var outdoor = new RoomClimate.Outdoor(20, 0.5);
        for (int heat : new int[]{0, 3}) {
            var room = new RoomClimate.Effects(true, 27, 9, heat, 0, 2, 0, 0, 0, 0.5);
            assertEquals(heat == 0, active(room.enclosed(), RoomClimate.read(room, outdoor, 0)));
        }
    }

    @Test void noDoubleCountingOrOfflineCatchup() {
        long tick = 9_000_000_000L;
        long first = sample(0, tick);
        assertEquals(1, minutes(first));
        assertEquals(first, sample(first, tick));
        assertEquals(first, sample(first, tick + INTERVAL - 1));
        assertEquals(2, minutes(sample(first, tick + INTERVAL)));
        assertEquals(2, minutes(sample(first, tick + 1000 * INTERVAL)));
        assertEquals(2, minutes(sample(first, 5)));
    }

    @Test void rotHasItsOwnGracePeriodAndNeighboursStagger() {
        for (Material m : Material.values()) {
            var delays = new HashSet<Integer>();
            for (long x = -256; x < 256; x++) {
                long p = (x << 38) | 64;
                int delay = m.minutes(p);
                delays.add(delay);
                assertTrue(delay >= 3 && delay <= 40);
                if (m == Material.TIMBER) assertTrue(delay >= 20);
                if (m == Material.ROT) assertTrue(delay >= 10 && delay <= 20);
            }
            assertTrue(delays.size() > 1);
        }
    }
}
