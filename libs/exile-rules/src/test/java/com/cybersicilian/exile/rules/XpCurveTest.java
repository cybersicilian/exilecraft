package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class XpCurveTest {
    @Test
    void matchesRuneScapeAnchors() {
        assertEquals(0, XpCurve.xpForLevel(1));
        assertEquals(83, XpCurve.xpForLevel(2));
        assertEquals(1_154, XpCurve.xpForLevel(10));
        assertEquals(13_034_431, XpCurve.xpForLevel(99));
        assertEquals(6_517_253, XpCurve.xpForLevel(92));
    }

    @Test
    void levelForXpInvertsTheTable() {
        for (int level = 1; level <= 99; level++) {
            assertEquals(level, XpCurve.levelForXp(XpCurve.xpForLevel(level)));
            if (level > 1) assertEquals(level - 1, XpCurve.levelForXp(XpCurve.xpForLevel(level) - 1));
        }
        assertEquals(99, XpCurve.levelForXp(200_000_000L));
        assertEquals(0, XpCurve.xpToNext(XpCurve.xpForLevel(99)));
    }

    @Test
    void onlyXpPastTheNinetyNineLineIsPastMax() {
        long cap = XpCurve.xpForLevel(XpCurve.MAX_LEVEL);
        assertEquals(0, XpCurve.pastMax(0, 1000));
        assertEquals(0, XpCurve.pastMax(cap - 500, 500), "reaching 99 exactly is not past it");
        assertEquals(200, XpCurve.pastMax(cap - 300, 500), "only what crosses the line");
        assertEquals(500, XpCurve.pastMax(cap + 10, 500), "all of it once past");
        assertEquals(0, XpCurve.pastMax(cap + 10, 0));
    }
}
