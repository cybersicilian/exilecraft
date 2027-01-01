package com.cybersicilian.exile_core.recipes.page;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.EffectThing;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HandDiagramTest {
    private static final PageKind HAND = new PageKind(ResourceLocation.parse("test:hand"), null, null);
    private static final PageKind STUMP = new PageKind(ResourceLocation.parse("test:stump"), null, null);
    private static final ResourceLocation ID = ResourceLocation.parse("test:recipe");
    private static final Things INPUT = Things.of(new EffectThing(null));

    @Test void handDiagramKeepsIngredientsAndAutofillInTheSameSlots() {
        var cells = new ArrayList<>(Collections.nCopies(9, Things.EMPTY));
        for (int n = 1; n <= 9; n++) {
            cells.set(n - 1, INPUT);
            var grid = new StationPages.Grid(cells, 3, 3, true, INPUT);
            var hand = new StationPages.Hand(HAND, ID, grid);
            if (n <= 4) {
                var bench = new StationPages.OwnStump(STUMP, ID, grid, false, null);
                var projected = assertInstanceOf(StationPages.Hand.class, StationPages.handDiagram(bench, HAND));
                assertEquals(bench.id(), projected.id());
                assertArrayEquals(bench.ownCells(), projected.ownCells());
            }
            assertEquals(ID, hand.id());
            assertEquals(HAND, hand.kind());
            assertEquals(Collections.nCopies(n, INPUT), hand.inputs());
            assertEquals(java.util.List.of(INPUT), hand.outputs());
            assertArrayEquals(grid.ownCells(), hand.ownCells());
            assertEquals(n <= 4, HandFill.fits(hand.ownCells(), 2));
            assertTrue(HandFill.fits(hand.ownCells(), 3));
            assertTrue(hand.byHand());
        }
    }

    @Test void noSecondCopyForAnExistingHandPageOrStationOnlyRecipe() {
        var cells = new ArrayList<>(Collections.nCopies(9, Things.EMPTY));
        cells.set(0, INPUT);
        var grid = new StationPages.Grid(cells, 1, 1, false, INPUT);
        assertNull(StationPages.handDiagram(new StationPages.OwnStump(STUMP, ID, grid, true, null), HAND));
        assertNull(StationPages.handDiagram(new StationPages.Stump(STUMP, ID, grid, false, null), HAND));
    }
}
