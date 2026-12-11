package com.cybersicilian.exile.rules.pottery;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ClayFormTest {
    /** A 2x2 base with a 2-cell rim on top. */
    private static final ClayPattern SMALL = ClayPattern.parse(List.of(
            List.of("##", "##"),
            List.of("#.", ".#")));

    @Test
    void parsesRowsAndCountsClay() {
        assertEquals(2, SMALL.height());
        assertEquals(6, SMALL.voxels());
        assertTrue(SMALL.get(0, 0, 0));
        assertTrue(SMALL.get(1, 1, 1));
        assertFalse(SMALL.get(1, 1, 0));
        assertEquals(1, SMALL.balls(ClayForm.VOXELS_PER_BALL));
        assertEquals(List.of("#.......", ".#......"), SMALL.rows().get(1).subList(0, 2));
        assertThrows(IllegalArgumentException.class, () -> ClayPattern.parse(List.of(List.of("#########"))));
    }

    @Test
    void strayClayIsNamedOnceTheLayerIsOtherwiseFull() {
        ClayForm f = new ClayForm();
        f.addBall();
        f.add(SMALL, 0, 0);
        f.add(SMALL, 5, 5);   // outside the pattern: stray
        assertEquals(0L, f.strayOnly(SMALL), "the layer still wants clay, so the stray is not yet the only thing wrong");
        f.add(SMALL, 1, 0);
        f.add(SMALL, 0, 1);
        f.add(SMALL, 1, 1);
        assertEquals(0, f.workingLayer(SMALL), "the stray keeps the work on the bottom layer");
        assertEquals(ClayPattern.bit(5, 5), f.strayOnly(SMALL));
        f.pinch(5, 5);
        assertEquals(1, f.workingLayer(SMALL));
        assertEquals(0L, f.strayOnly(SMALL));
    }

    @Test
    void worksBottomLayerFirstAndCompletes() {
        ClayForm f = new ClayForm();
        assertEquals(ClayForm.Add.NEEDS_CLAY, f.add(SMALL, 0, 0));
        f.addBall();
        assertEquals(0, f.workingLayer(SMALL));
        assertEquals(ClayForm.Add.ADDED, f.add(SMALL, 0, 0));
        assertEquals(ClayForm.Add.OCCUPIED, f.add(SMALL, 0, 0));
        f.add(SMALL, 1, 0);
        f.add(SMALL, 0, 1);
        assertEquals(0, f.workingLayer(SMALL));
        assertEquals(ClayPattern.bit(1, 1), f.missing(SMALL, 0), "the ghost shows the one cell left");
        f.add(SMALL, 1, 1);
        assertEquals(1, f.workingLayer(SMALL), "a finished layer moves the work up");
        f.add(SMALL, 0, 0);
        assertFalse(f.matches(SMALL));
        f.add(SMALL, 1, 1);
        assertTrue(f.matches(SMALL));
        assertEquals(ClayForm.Add.DONE, f.add(SMALL, 0, 1));
        assertEquals(0, f.ballsLeftOver(), "a six-voxel piece still costs its one ball");
    }

    @Test
    void mistakesShowAndPinchAway() {
        ClayForm f = new ClayForm();
        f.addBall();
        f.add(SMALL, 5, 5);
        assertEquals(ClayPattern.bit(5, 5), f.extra(SMALL, 0));
        assertEquals(0, f.pinch(5, 5));
        assertEquals(-1, f.pinch(5, 5));
        assertEquals(0, f.extra(SMALL, 0));
        assertEquals(ClayForm.VOXELS_PER_BALL, f.banked(), "pinched clay goes back to the bank");
    }

    @Test
    void pinchingALowerLayerReopensIt() {
        ClayForm f = new ClayForm();
        f.addBall();
        for (int[] c : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) f.add(SMALL, c[0], c[1]);
        f.add(SMALL, 0, 0); // layer 1
        assertEquals(1, f.pinch(0, 0), "the top of the column goes first");
        assertEquals(0, f.pinch(0, 0));
        assertEquals(0, f.workingLayer(SMALL));
        assertEquals(1, f.outlineLayers(SMALL));
    }

    @Test
    void clayIsNeverMadeOrLost() {
        ClayForm f = new ClayForm();
        f.addBall();
        f.addBall();
        for (int i = 0; i < 5; i++) f.add(SMALL, i % 2, i / 2 % 2);
        assertEquals(2, f.ballsBack());
        ClayForm saved = new ClayForm(f.layers(), f.banked());
        assertEquals(f.voxels(), saved.voxels());
        assertEquals(2, saved.ballsBack());
    }

    @Test
    void finishedPieceCostsItsVoxelsToTheNearestBall() {
        ClayPattern crucible = ClayPattern.parse(List.of(
                List.of("######", "######", "######", "######", "######", "######"),
                List.of("#####", "#...#", "#...#", "#...#", "#####")));
        ClayForm f = new ClayForm();
        for (int i = 0; i < 4; i++) f.addBall();
        for (int y = 0; y < 2; y++)
            for (int z = 0; z < 8; z++)
                for (int x = 0; x < 8; x++) if (crucible.get(x, y, z)) f.add(crucible, x, z);
        assertTrue(f.matches(crucible));
        assertEquals(52, f.voxels());
        assertEquals(3, f.ballsCost(), "52 voxels round to three balls");
        assertEquals(1, f.ballsLeftOver(), "the fourth ball put in comes back");
        ClayForm g = new ClayForm();
        g.addBall();
        assertEquals(1, g.ballsCost(), "even an empty piece costs a ball");
    }

    @Test
    void namesTheVoxelAPinchTakesAndTheCellAnAddFills() {
        ClayForm f = new ClayForm();
        f.addBall();
        assertEquals(-1, f.top(0, 0), "an empty column has nothing to pinch");
        assertEquals(0, f.addLayer(SMALL, 0, 0));
        for (int[] c : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) f.add(SMALL, c[0], c[1]);
        f.add(SMALL, 1, 0); // clay the rim doesn't want
        assertEquals(1, f.top(1, 0), "a pinch takes the top voxel");
        assertEquals(0, f.top(0, 1));
        assertEquals(-1, f.addLayer(SMALL, 1, 0), "an add can't go on a filled cell");
        assertEquals(1, f.addLayer(SMALL, 0, 0));
        assertEquals(-1, f.addLayer(null, 0, 0));
        assertEquals(1, f.pinch(1, 0));
        assertEquals(0, f.top(1, 0));
    }
}
