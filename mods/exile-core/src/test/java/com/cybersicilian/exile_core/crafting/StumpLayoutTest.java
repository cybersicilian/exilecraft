package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.CraftGrid;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StumpLayoutTest {
    @Test void everyOuterRingSubsetKeepsShapelessInputsOnUsableCells() {
        for (int side = 3; side <= CraftGrid.MAX; side++) {
            long inner = CraftGrid.square(side - 1).bits();
            long ring = CraftGrid.square(side).bits() ^ inner;
            for (long mask = ring; ; mask = (mask - 1) & ring) {
                checkShapeless(new CraftGrid(side, inner | mask));
                if (mask == 0) break;
            }
        }
    }

    private static void checkShapeless(CraftGrid grid) {
        int side = grid.ringCap();
        var inputs = IntStream.rangeClosed(1, side * side).boxed().toList();
        for (int n = 1; n <= inputs.size(); n++) {
            var placement = RecipeRack.shapeless(grid, n);
            if (n > grid.size()) {
                assertNull(placement);
                continue;
            }
            var shown = RecipeRack.diagram(side, placement, inputs.subList(0, n), 0);
            assertEquals(side * side, shown.size());
            int seen = 0;
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i) == 0) continue;
                assertTrue(grid.owns(i / side, i % side));
                assertEquals(++seen, shown.get(i));
            }
            assertEquals(n, seen);
        }
    }

    @Test void narrowPathsThroughMultipleIncompleteRingsKeepOffsetsAndMirrors() {
        for (int side = 4; side <= CraftGrid.MAX; side++) {
            var bench = new CraftGrid(side);
            String row = "x".repeat(side);
            for (int c = 2; c < side; c++) {
                assertNull(bench.place(new String[]{row}));
                assertTrue(bench.buy(1, c));
            }
            var placement = bench.place(new String[]{" ".repeat(side - 1) + "x", row});
            var inputs = IntStream.rangeClosed(1, side + 1).boxed().toList();
            var shown = RecipeRack.diagram(side, placement, inputs, 0);
            assertEquals(1, shown.get(0));
            for (int col = 0; col < side; col++) assertEquals(side + 1 - col, shown.get(side + col));
            assertNull(bench.place(new String[]{row, row}));
            checkShapeless(bench);
        }
    }

    @Test void shapedSlipsFollowOffsetsMirrorsAndIngredientIdentity() {
        CraftGrid stump = new CraftGrid(3);
        assertNull(stump.place(new String[]{"abc"}));
        assertTrue(stump.buy(1, 2));
        var row = stump.place(new String[]{"abc"});
        assertEquals(List.of("-", "-", "-", "a", "b", "c", "-", "-", "-"),
                RecipeRack.diagram(3, row, List.of("a", "b", "c"), "-"));
        var mirrored = stump.place(new String[]{"  a", "bcd"});
        assertEquals(List.of("a", "-", "-", "d", "c", "b", "-", "-", "-"),
                RecipeRack.diagram(3, mirrored, List.of("a", "b", "c", "d"), "-"));
    }
}
