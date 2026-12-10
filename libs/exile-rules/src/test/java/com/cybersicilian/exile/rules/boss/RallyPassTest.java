package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.RallyPass.Need;
import com.cybersicilian.exile.rules.boss.RallyPass.Touch;
import org.junit.jupiter.api.Test;

/** #733: the Sun Spirit's rally: touches by enough players make the ice crystal ready, the next strike drives it. */
class RallyPassTest {
    @Test
    void oneStrikerAloneCannotReadyAGroupRally() {
        RallyPass<String> r = new RallyPass<>(Need.forGroup(4, false), 0, 0);
        assertEquals(Touch.RALLY, r.touch("a", 1));
        assertEquals(Touch.RALLY, r.touch("a", 2));
        assertEquals(Touch.RALLY, r.touch("a", 3));
        assertFalse(r.ready(), "three touches, one player");
        assertEquals(Touch.READY, r.touch("b", 4));
        assertEquals(Touch.DRIVE, r.touch("a", 5));
        assertTrue(r.driven());
    }

    @Test
    void threeTouchesByTwoPlayersThenTheDrive() {
        RallyPass<String> r = new RallyPass<>(Need.forGroup(4, false), 0, 0);
        assertEquals(1, r.frost());
        assertEquals(Touch.RALLY, r.touch("a", 1));
        assertEquals(Touch.RALLY, r.touch("b", 2));
        assertEquals(Touch.READY, r.touch("a", 3));
        assertEquals(4, r.frost());
        assertEquals(Touch.DRIVE, r.touch("c", 4));
    }

    @Test
    void scalingByGroupSize() {
        assertEquals(new Need(2, 1), Need.forGroup(1, false));
        assertEquals(new Need(3, 2), Need.forGroup(2, false));
        assertEquals(new Need(4, 3), Need.forGroup(8, false));
        assertEquals(new Need(3, 1), Need.forGroup(1, true), "the Last Cold alone: three touches");
        assertEquals(new Need(4, 2), Need.forGroup(2, true), "never more players than fight");
        assertEquals(new Need(4, 3), Need.forGroup(4, true), "four touches, at least three players");
    }

    @Test
    void frostMeltsOneTouchPerSpanWithoutATouch() {
        RallyPass<String> r = new RallyPass<>(Need.forGroup(4, false), 60, 0);
        r.touch("a", 0);
        r.touch("b", 10);
        r.touch("a", 20);
        assertTrue(r.ready());
        assertFalse(r.melt(79));
        assertTrue(r.melt(80));
        assertFalse(r.ready(), "melting takes it back below ready");
        assertEquals(2, r.touches());
        assertFalse(r.melt(139));
        assertTrue(r.melt(140));
        assertEquals("a", r.last());
    }

    @Test
    void neverMeltsWithoutAMeltSpan() {
        RallyPass<String> r = new RallyPass<>(Need.forGroup(4, false), 0, 0);
        r.touch("a", 0);
        assertFalse(r.melt(10_000));
    }

    @Test
    void pickTakesTheNearestInsideTheCone() {
        double[] look = {1, 0, 0};
        double[][] others = {
            {10, 0, 0}, // dead ahead, far
            {5, 0, 2}, // about 22 degrees off, nearer
            {3, 0, 3}, // 45 degrees off: outside
            {-2, 0, 0}, // behind
        };
        assertEquals(1, RallyPass.pick(look, others, RallyPass.CONE_DEGREES));
        assertEquals(-1, RallyPass.pick(new double[] {0, 0, 1}, new double[][] {{1, 0, 0}}, RallyPass.CONE_DEGREES));
    }

    @Test
    void theArcLandsOnTheReceiver() {
        double[] off = {12, 1.5, -6};
        double g = 0.04, speed = 0.6;
        double[] v = RallyPass.arc(off, speed, g);
        double x = 0, y = 0, z = 0, vy = v[1];
        for (int i = 0; i < (int) v[3]; i++) {
            x += v[0];
            y += vy;
            z += v[2];
            vy -= g;
        }
        assertEquals(12, x, 1e-9);
        assertEquals(1.5, y, 1e-9);
        assertEquals(-6, z, 1e-9);
        assertTrue(Math.hypot(v[0], v[2]) <= speed + 1e-9);
    }
}
