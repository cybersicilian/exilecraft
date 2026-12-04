package com.cybersicilian.primal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SculptTest {
    /** A 2x2 base with one voxel on top of its north-west corner, then a second on the south-east. */
    private static final Voxels SMALL = Voxels.parse(List.of(
            List.of("##", "##"),
            List.of("#.", ".#")));

    @Test
    void worksLayerByLayerFromTheBottom() {
        Sculpt f = new Sculpt();
        assertEquals(Sculpt.Add.NEEDS_STOCK, f.add(SMALL, 0, 0));
        f.bank(Sculpt.VOXELS_PER_ITEM);
        assertEquals(Sculpt.Add.ADDED, f.add(SMALL, 0, 0));
        assertEquals(Sculpt.Add.OCCUPIED, f.add(SMALL, 0, 0));
        f.add(SMALL, 1, 0);
        f.add(SMALL, 0, 1);
        assertEquals(Grid.bit(1, 1), f.missing(SMALL, 0), "the ghost shows the one cell left");
        f.add(SMALL, 1, 1);
        assertEquals(1, f.workingLayer(SMALL), "a finished layer moves the work up");
        f.add(SMALL, 0, 0);
        assertFalse(f.matches(SMALL));
        f.add(SMALL, 1, 1);
        assertTrue(f.matches(SMALL));
        assertEquals(Sculpt.Add.DONE, f.add(SMALL, 0, 1));
        assertEquals(0, f.itemsLeftOver(Sculpt.VOXELS_PER_ITEM), "10 voxels in the bank is less than a ball");
    }

    @Test
    void mistakesShowAndComeAway() {
        Sculpt f = new Sculpt();
        f.bank(Sculpt.VOXELS_PER_ITEM);
        f.add(SMALL, 5, 5);
        assertEquals(Grid.bit(5, 5), f.extra(SMALL, 0));
        assertEquals(0, f.take(5, 5));
        assertEquals(-1, f.take(5, 5));
        assertEquals(Sculpt.VOXELS_PER_ITEM, f.banked(), "taken clay goes back to the bank");
    }

    @Test
    void takingALowerLayerReopensIt() {
        Sculpt f = new Sculpt();
        f.bank(Sculpt.VOXELS_PER_ITEM);
        for (int[] c : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) f.add(SMALL, c[0], c[1]);
        f.add(SMALL, 0, 0);
        assertEquals(1, f.take(0, 0), "the top of the column goes first");
        assertEquals(0, f.take(0, 0));
        assertEquals(0, f.workingLayer(SMALL));
        assertEquals(1, f.outlineLayers(SMALL));
    }

    @Test
    void materialIsNeverMadeOrLost() {
        Sculpt f = new Sculpt();
        f.bank(16);
        f.bank(16);
        for (int i = 0; i < 5; i++) f.add(SMALL, i % 2, i / 2 % 2);
        assertEquals(2, f.itemsBack(16));
        Sculpt saved = new Sculpt(f.layers(), f.banked());
        assertEquals(f.voxels(), saved.voxels());
        assertEquals(2, saved.itemsBack(16));
    }
}
