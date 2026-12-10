package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Killing grounds and lures (#1912): traps on a stretch pull fighters less, and a lure picks the next wave's side. */
class KillingGroundTest {
    static final Map<RaidRole, Integer> FIGHTERS = Map.of(RaidRole.FIGHTER, 10);

    static List<Front> ring(Front all) {
        return new ArrayList<>(Collections.nCopies(Approach.SIDES, all));
    }

    static Front trapped(int traps) {
        return new Front(0, false, false, 0, 0, false, traps);
    }

    @Test
    void aTrappedStretchPullsFightersLess() {
        double open = WeakPoints.pull(RaidRole.FIGHTER, Front.OPEN);
        double wired = WeakPoints.pull(RaidRole.FIGHTER, trapped(4));
        assertTrue(wired < open, "four traps on the way in: " + wired + " against " + open);
        assertTrue(WeakPoints.pull(RaidRole.FIGHTER, trapped(8)) < wired, "more traps, less pull");
        assertEquals(WeakPoints.pull(RaidRole.FLIER, Front.OPEN), WeakPoints.pull(RaidRole.FLIER, trapped(4)), 1e-9,
                "fliers pass over the wire");
        assertTrue(WeakPoints.pull(RaidRole.FIGHTER, trapped(4)) > WeakPoints.pull(RaidRole.FIGHTER, Front.OPEN.withGuns(4)),
                "a trap weighs less than a gun");
    }

    @Test
    void theNextWaveGoesWhereTheGroundIsntTrapped() {
        List<Front> fronts = ring(trapped(6));
        fronts.set(5, Front.OPEN);
        assertEquals(5, Approach.side(1, 0, fronts, FIGHTERS), "every side wired but the fifth");
        assertEquals(5, Approach.weakest(fronts, FIGHTERS));
    }

    @Test
    void aLureTurnsTheNextWave() {
        List<Front> fronts = ring(Front.OPEN);
        fronts.set(5, Front.OPEN.withGuns(4)); // the gunned side, where the town wants to fight
        int unlured = Approach.side(1, 0, fronts, FIGHTERS);
        assertNotEquals(5, unlured, "left alone the wave shuns the guns");
        assertEquals(5, Approach.side(1, 0, fronts, FIGHTERS, 5), "a bell rung on the fifth side draws it there");
        assertEquals(0, Approach.side(2, 0, fronts, FIGHTERS, 0), "even back to the side the last came from");
        assertEquals(0, Approach.side(0, 0, fronts, FIGHTERS, 5), "the first wave keeps the herald's side");
        assertEquals(unlured, Approach.side(1, 0, fronts, FIGHTERS, -1), "no lure, no change");
    }

    @Test
    void aBellsBearingFallsOnItsNearestSide() {
        double first = Math.PI / 2; // side 0 to the south
        assertEquals(0, Approach.nearest(first, Math.PI / 2));
        assertEquals(2, Approach.nearest(first, Math.PI)); // west: a quarter round
        assertEquals(6, Approach.nearest(first, 0)); // east: three quarters round
        assertEquals(1, Approach.nearest(first, Math.PI / 2 + Math.PI / 4 + 0.1));
        assertEquals(0, Approach.nearest(first, Math.PI / 2 + Math.PI * 2), "a whole turn round is the same side");
    }
}
