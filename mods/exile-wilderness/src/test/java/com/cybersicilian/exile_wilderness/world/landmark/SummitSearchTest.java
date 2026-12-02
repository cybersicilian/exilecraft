package com.cybersicilian.exile_wilderness.world.landmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** One landmark per summit, in the chunk the summit stands in; bumps and low ground get none. */
class SummitSearchTest {
    /** A cone: height falls off linearly from (cx, cz). */
    private static SummitSearch.Field cone(int cx, int cz, double top, double slope) {
        return (x, z) -> top - slope * Math.hypot(x - cx, z - cz);
    }

    /** Every chunk in a square of chunks asks; the summits found. */
    private static List<SummitSearch.Summit> sweep(SummitSearch.Field f, int chunks, double minHeight, int prominence) {
        List<SummitSearch.Summit> found = new ArrayList<>();
        for (int cx = -chunks; cx <= chunks; cx++) {
            for (int cz = -chunks; cz <= chunks; cz++) {
                SummitSearch.Summit s = SummitSearch.in(cx * 16, cz * 16, f, minHeight, prominence);
                if (s != null) {
                    found.add(s);
                }
            }
        }
        return found;
    }

    @Test
    void aConeGetsOneSummitInTheChunkItStandsIn() {
        List<SummitSearch.Summit> found = sweep(cone(37, -21, 600, 2), 12, 320, 96);
        assertEquals(1, found.size());
        SummitSearch.Summit s = found.get(0);
        assertEquals(37, s.x());
        assertEquals(-21, s.z());
        assertEquals(600, s.height(), 1e-9);
    }

    @Test
    void twoPeaksFarApartGetOneEach() {
        SummitSearch.Field a = cone(-60, 0, 700, 3);
        SummitSearch.Field b = cone(90, 40, 650, 3);
        List<SummitSearch.Summit> found = sweep((x, z) -> Math.max(a.at(x, z), b.at(x, z)), 12, 320, 96);
        assertEquals(2, found.size());
    }

    @Test
    void aBumpUnderAHigherPeakIsNoSummit() {
        SummitSearch.Field main = cone(0, 0, 800, 3);
        SummitSearch.Field bump = cone(60, 0, 640, 8); // a knob on the shoulder, 60 blocks from the top
        List<SummitSearch.Summit> found = sweep((x, z) -> Math.max(main.at(x, z), bump.at(x, z)), 12, 320, 96);
        assertEquals(1, found.size());
        assertEquals(0, found.get(0).x());
    }

    @Test
    void lowGroundAndAnUnwiredFieldGetNone() {
        assertTrue(sweep(cone(0, 0, 300, 2), 6, 320, 96).isEmpty());
        assertNull(SummitSearch.in(0, 0, (x, z) -> Double.NaN, 320, 96));
    }

    @Test
    void theHighestTopAndTheBreadthComeFromTheRealHeights() {
        // A ridge topping out at (4, -4) with a crag beside it, off the coarse grid: the fine pass finds the crag.
        SummitSearch.Heights spire = (x, z) -> x == 5 && z == -3 ? 900 : 880 - Math.abs(x - 4) - Math.abs(z + 4);
        SummitSearch.Top top = SummitSearch.highest(0, 0, 12, spire);
        assertNotNull(top);
        assertEquals(5, top.x());
        assertEquals(-3, top.z());
        assertEquals(900, top.y());
        assertEquals(1.0, SummitSearch.breadth(0, 0, 500, 12, 3, (x, z) -> 500), 1e-9);
        assertEquals(0.0, SummitSearch.breadth(0, 0, 500, 12, 3, (x, z) -> x == 0 && z == 0 ? 500 : 400), 1e-9);
    }

    @Test
    void longNamesWrapOnTheSign() {
        String[] lines = SignLines.of("The Watch of Greywether", "Height 1,042");
        assertEquals("The Watch of", lines[0]);
        assertEquals("Greywether", lines[1]);
        assertEquals("Height 1,042", lines[3]);
        assertEquals("Mount Ash", SignLines.of("Mount Ash", "Height 400")[0]);
    }
}
