package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.command.BuildQueue.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildQueueTest {
    @Test void anotherCommanderCannotUndoAnOrderFromAnOldView() {
        Policy first = Policy.DEFAULT.change(0, Change.PRIORITY).orElseThrow();
        Policy paused = first.change(1, Change.TOGGLE).orElseThrow();
        assertEquals(Mode.PAUSED, paused.mode());
        assertTrue(paused.change(2, Change.PRIORITY).isEmpty());
        Policy again = paused.change(2, Change.TOGGLE).orElseThrow();
        assertEquals(Mode.FIRST, again.mode());
        assertTrue(again.change(1, Change.TOGGLE).isEmpty());
        assertEquals(Mode.NORMAL, again.change(3, Change.PRIORITY).orElseThrow().mode());
        assertEquals(Mode.NORMAL, Mode.saved(""));
    }

    @Test void onlyOneSiteCanCountTheSamePlanks() {
        var stock = new Stock<>(Map.of("planks", 12L, "stone", 30L));
        assertEquals(12, stock.available("planks", 8, false));
        assertEquals(4, stock.available("planks", 10, true));
        assertEquals(4, stock.available("planks", 6, false));
        assertEquals(0, stock.available("planks", 4, false));
        assertEquals(30, stock.available("stone", 15, false));
    }

    @Test void issuedPlansAndSkippedStepsAreNotStandingWalls() {
        assertEquals(0, BuildQueue.progress(24, 24, 0, 100));
        assertEquals(38, BuildQueue.progress(50, 10, 2, 100));
        assertEquals(99, BuildQueue.progress(100, 0, 0, 100));
        assertEquals(0, BuildQueue.progress(0, 12, 0, 0));
    }
}
