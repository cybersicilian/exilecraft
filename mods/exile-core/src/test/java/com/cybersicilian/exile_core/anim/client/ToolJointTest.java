package com.cybersicilian.exile_core.anim.client;

import static com.cybersicilian.exile_core.anim.client.ToolJoint.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.anim.WorkBeat;
import org.junit.jupiter.api.Test;

class ToolJointTest {
    @Test
    void rigidHandlesAndNozzleStayOutOfThePleats() {
        for (int row = 0; row <= 3; row++)
            for (int x = 9; x <= 13; x++) assertEquals(Leaf.UPPER, BELLOWS.leaf(x, row, ""));
        for (int row = 11; row <= 15; row++)
            for (int x = 0; x <= 5; x++) assertEquals(Leaf.PIN, BELLOWS.leaf(x, row, ""));
        for (int x = 7; x <= 12; x++) assertEquals(Leaf.LOWER, BELLOWS.leaf(x, 10, ""));
        assertEquals(0, Leaf.PIN.turn);
        assertEquals(0, Leaf.PIN.depth);
        float previous = -1;
        for (int x = 6; x <= 10; x++) {
            float turn = BELLOWS.leaf(x, 7, "").turn;
            assertTrue(turn > previous && turn < 1);
            previous = turn;
        }
        assertEquals(8, BELLOWS.angle(WorkBeat.PUMP, .45f / .8f), .001);
        assertEquals(0, BELLOWS.angle(WorkBeat.PUMP, 1));
    }

    @Test
    void crossedLeversShareThePinAndGripThroughTheQuench() {
        assertEquals(Leaf.PIN, TONGS.leaf(8, 5, ""));
        assertEquals(Leaf.UPPER, TONGS.leaf(12, 0, ""));
        assertEquals(Leaf.UPPER, TONGS.leaf(4, 15, ""));
        assertEquals(Leaf.LOWER, TONGS.leaf(14, 2, ""));
        assertEquals(Leaf.LOWER, TONGS.leaf(0, 12, ""));
        assertEquals(Leaf.PIN, CUTTERS.leaf(9, 5, "wire_cutters/pivot_iron"));
        for (int i = 25; i <= 85; i++) assertEquals(10, TONGS.angle(WorkBeat.QUENCH, i / 100f));
        assertEquals(0, TONGS.angle(WorkBeat.QUENCH, 1));
    }

    @Test
    void shearClipHasTwoSnipsAndOpensAtRest() {
        assertEquals(Leaf.PIN, SHEARS.leaf(4, 13, ""));
        assertEquals(Leaf.UPPER, SHEARS.leaf(11, 2, ""));
        assertEquals(Leaf.LOWER, SHEARS.leaf(13, 4, ""));
        for (float t : new float[]{0, .55f, 1}) assertEquals(0, SHEARS.angle(WorkBeat.SHEAR, t));
        for (float t : new float[]{.4f, .7f}) assertEquals(6, SHEARS.angle(WorkBeat.SHEAR, t));
    }
}
