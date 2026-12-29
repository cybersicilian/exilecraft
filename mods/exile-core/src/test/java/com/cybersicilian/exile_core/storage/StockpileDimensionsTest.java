package com.cybersicilian.exile_core.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile.rules.Stockpiles.Size;
import com.cybersicilian.exile_core.storage.StockpileDimensions.Advice;
import java.util.List;
import org.junit.jupiter.api.Test;

class StockpileDimensionsTest {
    private static final Size SMALL = new Size(0, 8, 2), LARGE = new Size(15, 16, 3);

    @Test void visitorsSeeTheSameInteriorWithoutBeingToldToMoveThePosts() {
        var area = Stockpiles.Area.inside(new Pos(4, 7, 10), new Pos(-3, 7, 1), 2);
        var owner = StockpileDimensions.of(area, 2, 15, true);
        var visitor = StockpileDimensions.of(area, 2, 30, false);
        assertEquals(new StockpileDimensions(6, 8, 2, 2, 15, true), owner);
        assertEquals(Advice.RAISE, owner.advice(LARGE));
        assertEquals(Advice.NONE, visitor.advice(LARGE));
        assertEquals(Advice.EXPAND, owner.advice(SMALL));
    }

    @Test void reducedClearanceAndSavedCapAreIndependentOfTheViewer() {
        var low = new StockpileDimensions(8, 8, 1, 2, 15, true);
        assertTrue(low.lowCeiling());
        assertNotEquals(Advice.RAISE, low.advice(LARGE));
        assertEquals(Advice.NONE, low.advice(SMALL));
        for (var pile : List.of(new StockpileDimensions(9, 8, 2, 2, 1, false),
                new StockpileDimensions(8, 9, 2, 2, 1, true), new StockpileDimensions(8, 8, 1, 3, 1, true))) {
            assertEquals(Advice.ABOVE_LIMIT, pile.advice(SMALL));
        }
    }

    @Test void customTiersUseTheEffectiveRuleAndKeepCurrentAndNextVisible() {
        var table = List.of(LARGE, SMALL, new Size(5, 9, 2), new Size(20, 18, 4), new Size(10, 12, 2),
                new Size(5, 11, 2), new Size(30, 28, 4), new Size(50, 36, 5));
        for (int level : List.of(1, 5, 14, 15, 20, 30, 50, 99)) {
            var d = new StockpileDimensions(6, 8, 2, 2, level, true);
            var visible = d.steps(table, 4);
            assertEquals(4, visible.size());
            assertTrue(visible.contains(Stockpiles.sizeFor(table, level)));
            table.stream().mapToInt(Size::minLevel).filter(n -> n > level).min().ifPresent(next ->
                    assertTrue(visible.contains(Stockpiles.sizeFor(table, next))));
            assertEquals(Stockpiles.DEFAULT_SIZES, d.steps(List.of(), 4));
        }
    }
}
