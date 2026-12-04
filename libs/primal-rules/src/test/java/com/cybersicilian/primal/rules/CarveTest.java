package com.cybersicilian.primal.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CarveTest {
    /** A blade: a two-wide strip down the middle. */
    private static final Voxels BLADE = Voxels.parseFlat(List.of(
            "...##...", "...##...", "...##...", "...##...", "...##...", "...##...", "...##...", "...##..."));
    /** A pick head: the top two rows. */
    private static final Voxels PICK = Voxels.parseFlat(List.of("########", "########"));

    @Test
    void parseReadsRowsTopFirstAndPadsShortRows() {
        long m = Grid.parse(List.of("#", ".#"));
        assertTrue(Grid.has(m, 0, 0));
        assertTrue(Grid.has(m, 1, 1));
        assertFalse(Grid.has(m, 1, 0));
        assertEquals(2, Grid.count(m));
        assertThrows(IllegalArgumentException.class, () -> Grid.parse(List.of("#?")));
        assertThrows(IllegalArgumentException.class, () -> Grid.parse(List.of("#########")));
    }

    @Test
    void knappingIsOneLayer() {
        long[] work = Carve.full(1);
        Carve.Stroke s = Carve.strike(work, BLADE, 0, 0);
        assertEquals(Carve.Outcome.CARVED, s.outcome());
        assertEquals(0, s.y());
        assertEquals(Carve.Outcome.EMPTY, Carve.strike(s.work(), BLADE, 0, 0).outcome());
        assertEquals(Carve.Outcome.RUINED, Carve.strike(s.work(), BLADE, 3, 0).outcome());
        assertEquals(63, Long.bitCount(s.work()[0]));
        assertEquals(47, Carve.left(s.work(), BLADE));
    }

    @Test
    void knockingOffEverythingElseFinishes() {
        long[] work = Carve.full(1);
        Carve.Stroke last = null;
        for (int z = 0; z < 8; z++) {
            for (int x = 0; x < 8; x++) {
                if (!BLADE.get(x, 0, z)) {
                    last = Carve.strike(work, BLADE, x, z);
                    work = last.work();
                }
            }
        }
        assertEquals(Carve.Outcome.DONE, last.outcome());
        assertTrue(Carve.done(work, BLADE));
    }

    @Test
    void aBlockIsCarvedFromTheTopDown() {
        Voxels bowl = Voxels.parse(List.of(
                List.of("########", "########", "########", "########", "########", "########", "########", "########"),
                List.of("########", "#......#", "#......#", "#......#", "#......#", "#......#", "#......#", "########")));
        assertTrue(bowl.heightmap(), "a bowl is a heightmap: its middle is just shorter");
        long[] work = Carve.full(8);
        Carve.Stroke s = Carve.strike(work, bowl, 3, 3);
        assertEquals(7, s.y(), "the top voxel goes first");
        assertEquals(Carve.Outcome.CARVED, s.outcome());
        assertTrue(Carve.fits(s.work(), bowl));
    }

    @Test
    void heightmapsHaveNoOverhangs() {
        Voxels step = Voxels.parse(List.of(List.of("##"), List.of("#.")));
        assertTrue(step.heightmap());
        Voxels overhang = Voxels.parse(List.of(List.of("#."), List.of("##")));
        assertFalse(overhang.heightmap());
    }

    @Test
    void theFirstStrokeChoosesAPatternThatSurvivesIt() {
        List<Voxels> patterns = List.of(PICK, BLADE);
        long[] work = Carve.full(1);
        assertEquals(1, Carve.choose(work, patterns, 0, 0), "the pick keeps (0,0), so the blade is chosen");
        assertEquals(0, Carve.choose(work, patterns, 3, 7), "the pick doesn't keep (3,7)");
        assertEquals(0, Carve.next(work, patterns, -1));
        assertEquals(1, Carve.next(work, patterns, 0));
        long[] cut = Carve.strike(work, BLADE, 0, 0).work();
        assertEquals(1, Carve.next(cut, patterns, 1), "the pick no longer fits, the blade still does");
    }

    @Test
    void untouchedOnlyWhenFull() {
        assertTrue(Carve.untouched(Carve.full(3)));
        assertFalse(Carve.untouched(Carve.strike(Carve.full(3), BLADE, 0, 0).work()));
        assertArrayEquals(new long[]{-1L, -1L}, Carve.full(2));
    }
}
