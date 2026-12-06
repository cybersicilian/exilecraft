package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LevelGapTest {
    @Test
    void bandsFollowTheActs() {
        assertEquals(0, LevelGap.band(1));
        assertEquals(0, LevelGap.band(5));
        assertEquals(1, LevelGap.band(6));
        assertEquals(10, LevelGap.band(100));
        assertEquals(10, LevelGap.band(400));
    }

    @Test
    void readsByBandGap() {
        assertEquals(LevelGap.Read.ON, LevelGap.read(30, 34));
        assertEquals(LevelGap.Read.BELOW, LevelGap.read(10, 34));
        assertEquals(LevelGap.Read.ABOVE, LevelGap.read(40, 34));
        assertEquals(LevelGap.Read.DANGER, LevelGap.read(60, 34));
        assertEquals(3, LevelGap.Read.DANGER.pips);
    }
}
