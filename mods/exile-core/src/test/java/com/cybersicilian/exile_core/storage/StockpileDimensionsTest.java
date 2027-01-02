package com.cybersicilian.exile_core.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile.rules.Stockpiles.Size;
import com.cybersicilian.exile_core.storage.StockpileDimensions.Advice;
import java.util.List;
import org.junit.jupiter.api.Test;

class StockpileDimensionsTest {
    private static final Size SMALL = new Size(8, 2), LARGE = new Size(16, 3);

    @Test void visitorsSeeTheSameInteriorWithoutBeingToldToMoveThePosts() {
        var area = Stockpiles.Area.inside(new Pos(4, 7, 10), new Pos(-3, 7, 1), 2);
        var owner = StockpileDimensions.of(area, 2, true);
        var visitor = StockpileDimensions.of(area, 2, false);
        assertEquals(new StockpileDimensions(6, 8, 2, 2, true), owner);
        assertEquals(Advice.RAISE, owner.advice(LARGE));
        assertEquals(Advice.NONE, visitor.advice(LARGE));
        assertEquals(Advice.EXPAND, owner.advice(SMALL));
    }

    @Test void reducedClearanceAndSavedCapAreIndependentOfTheViewer() {
        var low = new StockpileDimensions(8, 8, 1, 2, true);
        assertTrue(low.lowCeiling());
        assertNotEquals(Advice.RAISE, low.advice(LARGE));
        assertEquals(Advice.NONE, low.advice(SMALL));
        for (var pile : List.of(new StockpileDimensions(9, 8, 2, 2, false),
                new StockpileDimensions(8, 9, 2, 2, true), new StockpileDimensions(8, 8, 1, 3, true))) {
            assertEquals(Advice.ABOVE_LIMIT, pile.advice(SMALL));
        }
    }
}
