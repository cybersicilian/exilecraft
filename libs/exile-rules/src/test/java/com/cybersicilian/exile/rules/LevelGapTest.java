package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LevelGapTest {
    @Test
    void bandsFollowTheActs() {
        assertEquals(0, LevelGap.band(1));
        assertEquals(0, LevelGap.band(50));
        assertEquals(1, LevelGap.band(51));
        assertEquals(10, LevelGap.band(999));
        assertEquals(10, LevelGap.band(4000));
    }

    @Test
    void readsByBandGap() {
        assertEquals(LevelGap.Read.ON, LevelGap.read(300, 340));
        assertEquals(LevelGap.Read.BELOW, LevelGap.read(100, 340));
        assertEquals(LevelGap.Read.ABOVE, LevelGap.read(400, 340));
        assertEquals(LevelGap.Read.DANGER, LevelGap.read(600, 340));
        // A weapon skill of 34 stands at level 340 (#1835).
        assertEquals(LevelGap.Read.ON, LevelGap.readForSkill(300, 34));
        assertEquals(LevelGap.Read.DANGER, LevelGap.readForSkill(600, 34));
        assertEquals(3, LevelGap.Read.DANGER.pips);
    }
}
