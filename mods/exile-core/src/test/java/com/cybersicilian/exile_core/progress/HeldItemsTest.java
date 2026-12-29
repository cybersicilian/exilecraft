package com.cybersicilian.exile_core.progress;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HeldItemsTest {
    private static final Map<String, Integer> ITEMS = Map.of("test:log", 2, "test:logs", 4, "test:stick", 8);

    @Test void alternativesCountOverlappingStacksOnce() {
        var rule = new HeldItems.Rule("test:log| test:log | test:logs");
        assertEquals(6, rule.count(ITEMS, (k, t) -> false));
        assertEquals(14, new HeldItems.Rule("").count(ITEMS, (k, t) -> false));
        assertEquals(0, new HeldItems.Rule(" | ").count(ITEMS, (k, t) -> false));
    }

    @Test void tagsStayLiveAlongsideGlobs() {
        var rule = new HeldItems.Rule("#test:wood |test:l*g*|test:log");
        assertEquals(14, rule.count(ITEMS, (id, tag) -> tag.location().getPath().equals("wood")));
        assertEquals(6, rule.count(ITEMS, (id, tag) -> false));
        assertEquals(0, rule.count(Map.of(), (id, tag) -> true));
    }
}
