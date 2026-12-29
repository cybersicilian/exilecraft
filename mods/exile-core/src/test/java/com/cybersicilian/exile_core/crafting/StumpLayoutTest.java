package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.CraftGrid;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StumpLayoutTest {
    @Test void everySubsetOfTheOuterRingKeepsShapelessInputsOnOwnedCells() {
        int[] outer = {2, 5, 6, 7, 8};
        for (int mask = 0; mask < 32; mask++) {
            long bits = CraftGrid.startBits(3);
            for (int i = 0; i < outer.length; i++) {
                int cell = outer[i];
                if ((mask & (1 << i)) != 0) bits |= 1L << (cell / 3 * CraftGrid.MAX + cell % 3);
            }
            CraftGrid stump = new CraftGrid(3, bits);
            for (int n = 1; n <= 9; n++) {
                var placement = RecipeRack.shapeless(stump, n);
                if (n > stump.size()) {
                    assertNull(placement);
                    continue;
                }
                var inputs = IntStream.rangeClosed(1, n).boxed().toList();
                var shown = RecipeRack.diagram(3, placement, inputs, 0);
                assertEquals(9, shown.size());
                assertEquals(inputs, shown.stream().filter(i -> i != 0).toList());
                for (int i = 0; i < 9; i++)
                    if (!stump.owns(i / 3, i % 3)) assertEquals(0, shown.get(i));
            }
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
