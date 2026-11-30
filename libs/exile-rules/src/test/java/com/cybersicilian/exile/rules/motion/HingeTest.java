package com.cybersicilian.exile.rules.motion;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.motion.Hinge.Axis;
import com.cybersicilian.exile.rules.motion.Hinge.Box;
import org.junit.jupiter.api.Test;

/** The shapes are vanilla's: a door and trapdoor are 3 px slabs (DoorBlock, TrapDoorBlock). */
class HingeTest {
    private static final double P = 1 / 16.0;
    // Door slabs, full height.
    private static final Box NORTH = new Box(0, 0, 0, 1, 1, 3 * P);
    private static final Box SOUTH = new Box(0, 0, 13 * P, 1, 1, 1);
    private static final Box WEST = new Box(0, 0, 0, 3 * P, 1, 1);
    private static final Box EAST = new Box(13 * P, 0, 0, 1, 1, 1);

    @Test
    void aDoorTurnsAboutTheVerticalEdgeItSharesWithItsOpenShape() {
        Hinge h = Hinge.solve(NORTH, WEST);
        assertNotNull(h);
        assertEquals(Axis.Y, h.axis());
        assertEquals(1.5 * P, h.pivotX(), 1e-9);
        assertEquals(1.5 * P, h.pivotZ(), 1e-9);
    }

    @Test
    void theTurnLandsOnTheOtherSlabAndBack() {
        for (Box[] pair : new Box[][] {{NORTH, WEST}, {WEST, NORTH}, {NORTH, EAST}, {SOUTH, EAST}, {SOUTH, WEST}, {EAST, NORTH}}) {
            Hinge h = Hinge.solve(pair[0], pair[1]);
            assertNotNull(h, "a quarter turn exists");
            double[] pivot = {h.pivotX(), h.pivotY(), h.pivotZ()};
            double[] landed = Hinge.rotate(h.axis(), pivot, pair[0].center(), h.sign() * Math.PI / 2);
            assertArrayEquals(pair[1].center(), landed, 1e-9);
        }
    }

    @Test
    void openingAndClosingTurnOppositeWays() {
        assertEquals(-Hinge.solve(NORTH, WEST).sign(), Hinge.solve(WEST, NORTH).sign());
    }

    @Test
    void aTrapdoorTurnsAboutAHorizontalEdge() {
        Box flat = new Box(0, 0, 0, 1, 3 * P, 1);
        Box upAgainstNorthWall = new Box(0, 0, 13 * P, 1, 1, 1);
        Hinge h = Hinge.solve(flat, upAgainstNorthWall);
        assertNotNull(h);
        assertEquals(Axis.X, h.axis());
        assertEquals(1.5 * P, h.pivotY(), 1e-9);
        assertEquals(14.5 * P, h.pivotZ(), 1e-9);

        Box top = new Box(0, 13 * P, 0, 1, 1, 1);
        Box upAgainstWestWall = new Box(13 * P, 0, 0, 1, 1, 1);
        Hinge t = Hinge.solve(top, upAgainstWestWall);
        assertNotNull(t);
        assertEquals(Axis.Z, t.axis());
    }

    @Test
    void shapesThatAreNotAQuarterTurnHaveNoHinge() {
        assertNull(Hinge.solve(NORTH, NORTH), "same slab: the overlap is a slab, not a column");
        assertNull(Hinge.solve(NORTH, SOUTH), "opposite slabs do not touch");
        assertNull(Hinge.solve(new Box(0, 0, 0, 1, 1, 1), WEST), "a full block is no panel");
        assertNull(Hinge.solve(NORTH, new Box(0, 0, 0, 3 * P, 1, 0.5)), "the turn would not land on a half-width panel");
    }

    @Test
    void pickSignSendsAGateLeafTowardsItsFacing() {
        double[] post = {P, 0.5, 0.5};
        double[] tip = {0.5, 0.5, 0.5};
        int south = Hinge.pickSign(Axis.Y, post, tip, new double[] {P, 0.5, 0.5 + (0.5 - P)});
        int north = Hinge.pickSign(Axis.Y, post, tip, new double[] {P, 0.5, 0.5 - (0.5 - P)});
        assertEquals(-south, north);
    }

    @Test
    void theEaseIsSymmetricSoAReversedSwingKeepsItsAngle() {
        for (double t = 0; t <= 1; t += 0.05) {
            assertEquals(1 - SwingTiming.ease(t), SwingTiming.ease(SwingTiming.reversed(t)), 1e-9);
        }
        assertEquals(0, SwingTiming.ease(0), 1e-12);
        assertEquals(1, SwingTiming.ease(1), 1e-12);
        assertEquals(0.5, SwingTiming.progress(2, 4, 0), 1e-12);
        assertEquals(1, SwingTiming.progress(10, 4, 0.5), 1e-12);
        assertEquals(1, SwingTiming.progress(0, 0, 0), 1e-12, "no duration: already there");
    }
}
