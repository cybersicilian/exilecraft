package com.cybersicilian.exile.rules.stealth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NoticeTest {
    /** A still, crouched, unarmoured target at {@code distance}, open to the sky. */
    private static Glimpse at(double daylight, double moon, int blockLight, double distance, double facing) {
        return new Glimpse(blockLight, 15, daylight, moon, distance, facing, 0, 0, true, 0, 0, false, false, false);
    }

    private static Glimpse day(double distance, double facing) { return at(1, 0, 0, distance, facing); }

    @Test
    void sneakingInDarknessBehindIsUnseen() {
        assertEquals(0, Notice.of(at(0, 0, 0, 3, -1)));
    }

    @Test
    void sneakingInDaylightInFrontIsSeen() {
        assertTrue(Notice.sees(day(4, 1)));
        assertTrue(Notice.sees(day(12, 1)));
    }

    @Test
    void darknessHidesInFrontButNotWithinTouch() {
        assertFalse(Notice.sees(at(0, 0, 0, 4, 1)));
        assertTrue(Notice.sees(at(0, 0, 0, 1, 1)));
        assertEquals(0, Notice.seen(at(0, 0, 0, 1, -1)), "touch is not felt from behind");
    }

    @Test
    void aTorchLightsTheNight() {
        assertTrue(Notice.sees(at(0, 0, 14, 4, 1)));
    }

    @Test
    void aFullMoonShowsMoreThanANewOne() {
        double full = Notice.seen(at(0, 1, 0, 2, 1)), none = Notice.seen(at(0, 0, 0, 2, 1));
        assertTrue(full > none, full + " vs " + none);
        assertFalse(Notice.sees(at(0, 1, 0, 6, 1)), "moonlight alone is too dim to tell on you");
    }

    @Test
    void distanceThinsSight() {
        assertTrue(Notice.seen(day(5, 1)) > Notice.seen(day(25, 1)));
        assertEquals(0, Notice.seen(day(Notice.SIGHT_RANGE, 1)));
    }

    @Test
    void peripheryCatchesLessAndBehindNothing() {
        assertTrue(Notice.seen(day(4, 0.2)) < Notice.seen(day(4, 1)));
        assertFalse(Notice.sees(day(4, 0.2)));
        assertEquals(0, Notice.seen(day(4, -0.5)));
    }

    @Test
    void coverHidesAndFoliageHidesLess() {
        Glimpse wall = new Glimpse(0, 15, 1, 0, 4, 1, 1, 0, true, 0, 0, false, false, false);
        Glimpse hedge = new Glimpse(0, 15, 1, 0, 4, 1, 0, 1, true, 0, 0, false, false, false);
        assertEquals(0, Notice.of(wall));
        assertTrue(Notice.seen(hedge) > 0 && Notice.seen(hedge) < Notice.seen(day(4, 1)));
        assertFalse(Notice.sees(hedge));
    }

    @Test
    void standingTallIsMoreVisibleThanCrouching() {
        Glimpse tall = new Glimpse(0, 15, 0.5, 0, 10, 1, 0, 0, false, 0, 0, false, false, false);
        Glimpse low = new Glimpse(0, 15, 0.5, 0, 10, 1, 0, 0, true, 0, 0, false, false, false);
        assertTrue(Notice.of(tall) > Notice.of(low));
    }

    @Test
    void blindObserversOnlyHearAndInvisibleTargetsShimmer() {
        assertEquals(0, Notice.of(new Glimpse(15, 15, 1, 0, 4, 1, 0, 0, true, 0, 0, false, true, false)));
        assertFalse(Notice.sees(new Glimpse(15, 15, 1, 0, 4, 1, 0, 0, false, 0, 0, false, false, true)));
    }

    @Test
    void stillTargetsMakeNoSoundAndPlateSprintsAreHeardBehind() {
        assertEquals(0, Notice.noise(0, 1, false, false));
        Glimpse plateSprint = new Glimpse(0, 0, 0, 0, 4, -1, 0, 0, false, Notice.SPRINT, 1, false, false, false);
        assertTrue(Notice.sees(plateSprint), "heard " + Notice.heard(plateSprint));
        Glimpse sneak = new Glimpse(0, 0, 0, 0, 4, -1, 0, 0, true, 0.06, 1, false, false, false);
        assertFalse(Notice.sees(sneak));
    }

    @Test
    void armourIsLouderAndThePerkSneaksQuieter() {
        assertTrue(Notice.noise(0.2, 1, false, false) > Notice.noise(0.2, 0, false, false));
        assertTrue(Notice.noise(0.2, 0, true, true) < Notice.noise(0.2, 0, true, false));
    }

    @Test
    void lightTakesTheBrighterOfBlockAndSky() {
        assertEquals(1, Notice.light(0, 15, 1, 0), 1e-9);
        assertEquals(Notice.MOONLIGHT, Notice.light(0, 15, 0, 1), 1e-9);
        assertEquals(0, Notice.light(0, 0, 1, 1), 1e-9, "no sky reaches a cave");
        assertEquals(10 / 15.0, Notice.light(10, 0, 0, 0), 1e-9);
    }
}
