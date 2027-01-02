package com.cybersicilian.exile_core.recipes.page;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.EffectThing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.Collections;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StationPagesTest {
    // Only occupancy matters. Avoid booting the item registry in a layout test.
    private static final Things INPUT = Things.of(new EffectThing(null));

    @Test void shapelessPreviewAndFillKeepSmallPatternsCompact() {
        var cells = new ArrayList<>(Collections.nCopies(9, Things.EMPTY));
        for (int n = 1; n <= 9; n++) {
            cells.set(n - 1, INPUT);
            var grid = new StationPages.Grid(cells, 3, 3, true, Things.EMPTY);
            int[] shown = IntStream.range(0, n).map(grid::slot).toArray();
            if (n == 3) assertArrayEquals(new int[]{0, 1, 3}, shown, "cordage");
            assertEquals(9, IntStream.range(0, 9).map(grid::slot).distinct().count());
            assertArrayEquals(shown, grid.ownCells());
            assertEquals(Math.max(0, n - 4), grid.outerCells());
            assertTrue(HandFill.fits(shown), n + " inputs");
        }
    }

    @Test void shapelessBenchRecipesKeepAllInputsThroughSixBySix() {
        for (int n = 10; n <= 36; n++) {
            int side = StationPages.Grid.shapelessSide(n);
            assertEquals(n <= 16 ? 4 : n <= 25 ? 5 : 6, side);
            var cells = new ArrayList<>(Collections.nCopies(side * side, Things.EMPTY));
            Collections.fill(cells.subList(0, n), INPUT);
            var grid = new StationPages.Grid(cells, side, side, true, Things.EMPTY, side, null);
            assertEquals(n, grid.used());
            assertEquals(0, grid.outerCells());
            for (int i = 0; i < cells.size(); i++) assertEquals(i, grid.slot(i));
        }
        assertTrue(StationPages.Grid.shapelessSide(37) > 6);
    }

    @Test void shapedRecipesKeepGapsAndUseTheFullWidth() {
        var cells = new ArrayList<>(Collections.nCopies(9, Things.EMPTY));
        cells.set(0, INPUT);
        cells.set(2, INPUT);
        var grid = new StationPages.Grid(cells, 3, 1, false, Things.EMPTY);
        assertArrayEquals(new int[]{0, 2}, grid.ownCells());
        assertEquals(1, grid.outerCells());
        assertTrue(HandFill.fits(grid.ownCells()));
    }

    @Test void fillRequiresDistinctPlacesOnTheActualGrid() {
        assertTrue(HandFill.fits(new int[]{0, 8}));
        assertFalse(HandFill.fits(new int[]{}));
        assertFalse(HandFill.fits(new int[]{-1}));
        assertFalse(HandFill.fits(new int[]{9}));
        assertFalse(HandFill.fits(new int[]{0, 0}));
    }
}
