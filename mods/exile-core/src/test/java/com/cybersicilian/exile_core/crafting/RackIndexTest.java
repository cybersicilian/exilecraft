package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

class RackIndexTest {
    @Test void sameLayoutReusesOrderButAReplacementOrReloadRebuilds() {
        var index = new RackIndex<String, Integer>();
        Object data = new Object();
        var runs = new AtomicInteger();
        for (int i = 0; i < 50; i++) {
            assertEquals(List.of(8, 1, 3), index.get(data, "stump2x2", () -> {
                runs.incrementAndGet();
                return List.of(8, 1, 3);
            }));
        }
        assertEquals(1, runs.get());
        assertEquals(List.of(9), index.get(data, "stump3x3", () -> List.of(9)));
        assertEquals(List.of(4), index.get(new Object(), "stump2x2", () -> List.of(4)));
        index.clear();
        assertTrue(index.get(data, "stump2x2", List::of).isEmpty());
    }

    @Test void manyPartiallyInlaidGridsDoNotAccumulate() {
        var index = new RackIndex<Integer, Integer>();
        Object data = new Object();
        for (int i = 0; i < 64; i++) index.get(data, i, () -> List.of(1));
        assertTrue(index.get(data, 0, List::of).isEmpty());
        assertEquals(List.of(1), index.get(data, 63, List::of));
    }
}
