package com.cybersicilian.exile.rules.ziggurat;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.ziggurat.ZigguratRun.State;
import org.junit.jupiter.api.Test;

class ZigguratRunTest {
    private static ZigguratRun sealed() {
        ZigguratRun run = new ZigguratRun();
        assertTrue(run.begin());
        assertTrue(run.seal());
        return run;
    }

    @Test
    void aDormantZigguratIsProtectedButNotLive() {
        ZigguratRun run = new ZigguratRun();
        assertTrue(run.isProtected());
        assertFalse(run.isLive());
        assertFalse(run.die(), "nobody is inside a dormant ziggurat");
        assertFalse(run.leave());
    }

    @Test
    void aPartyThatStepsBackOutLetsItSleepAgain() {
        ZigguratRun run = new ZigguratRun();
        run.begin();
        assertTrue(run.isLive());
        assertTrue(run.stand());
        assertEquals(State.DORMANT, run.state());
    }

    @Test
    void sealingWakesTheFirstFloorAndYouCannotLeaveUntilItIsCleared() {
        ZigguratRun run = sealed();
        assertEquals(1, run.reached());
        assertFalse(run.floorCleared());
        assertFalse(run.leave());
        assertFalse(run.canWake(2), "the stair is sealed until floor 1 is cleared");
        assertTrue(run.clear(1));
        assertTrue(run.floorCleared());
        assertFalse(run.clear(1), "a floor clears once");
    }

    @Test
    void climbingCommitsYouToTheNextFloor() {
        ZigguratRun run = sealed();
        run.clear(1);
        assertFalse(run.wake(3), "floors are climbed in order");
        assertTrue(run.wake(2));
        assertFalse(run.leave(), "floor 2 is awake and not cleared");
        assertTrue(run.clear(2));
        assertTrue(run.leave());
        assertEquals(State.ABANDONED, run.state());
        assertFalse(run.isProtected());
        assertFalse(run.begin(), "an abandoned ziggurat can't be run again");
    }

    @Test
    void aDeathInsideCollapsesIt() {
        ZigguratRun run = sealed();
        run.clear(1);
        run.wake(2);
        assertTrue(run.die());
        assertEquals(State.COLLAPSED, run.state());
        assertFalse(run.isProtected());
        assertFalse(run.leave());
    }

    @Test
    void theApexIsTheLastFloor() {
        ZigguratRun run = sealed();
        for (int f = 1; f < ZigguratPlan.FLOORS; f++) {
            assertTrue(run.clear(f));
            assertTrue(run.wake(f + 1));
        }
        assertTrue(run.clear(ZigguratPlan.FLOORS));
        assertTrue(run.conquered());
        assertFalse(run.canWake(ZigguratPlan.FLOORS + 1));
        assertTrue(run.leave());
    }

    @Test
    void escapingMidFloorForsakesItForGood() {
        ZigguratRun run = sealed();
        assertFalse(run.leave());
        assertTrue(run.forsake());
        assertEquals(State.ABANDONED, run.state());
        assertFalse(run.isProtected());
        assertFalse(run.die());
        assertFalse(new ZigguratRun().forsake());
    }

    @Test
    void aSavedRunMustBeConsistent() {
        assertThrows(IllegalArgumentException.class, () -> new ZigguratRun(State.RUNNING, 3, 1));
        assertThrows(IllegalArgumentException.class, () -> new ZigguratRun(State.RUNNING, 2, 3));
        assertEquals(4, new ZigguratRun(State.RUNNING, 5, 4).cleared());
    }
}
