package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlanTest {
    private static final Map<String, Plan.Way> WAYS = Map.of(
            "plank", new Plan.Way("plank", List.of(new Plan.Part(List.of("log"), 1)), Map.of("plank", 4L)),
            "stick", new Plan.Way("stick", List.of(new Plan.Part(List.of("plank"), 2)), Map.of("stick", 4L)),
            "torch", new Plan.Way("torch", List.of(new Plan.Part(List.of("coal", "charcoal"), 1), new Plan.Part(List.of("stick"), 1)), Map.of("torch", 4L)),
            "charcoal", new Plan.Way("charcoal", List.of(new Plan.Part(List.of("log"), 1)), Map.of("charcoal", 1L)));

    @Test
    void alternativesUseEachUnitOnceAndSkipSelfRecipes() {
        var part = new Plan.Part(List.of("coal", "charcoal"), 2);
        var batch = new Plan.Way("heat", List.of(part, part), Map.of("heat", 1L));
        assertEquals(1L, Plan.shortfall("heat", batch, Map.of("coal", 1L, "charcoal", 2L)));
        assertEquals(0L, Plan.shortfall("heat", batch, Map.of("charcoal", 4L)));
        assertEquals(4L, Plan.shortfall("heat", batch, Map.of()));
        assertEquals(Long.MAX_VALUE, Plan.shortfall("torch", batch, Map.of()));
        var loop = new Plan.Way("heat", List.of(new Plan.Part(List.of("heat"), 1)), batch.out());
        assertEquals(Long.MAX_VALUE, Plan.shortfall("heat", loop, Map.of("heat", 1L)));
    }

    private static Plan.Result plan(String thing, long n, Map<String, Long> store) {
        return Plan.work(List.of(new Plan.Goal(thing, n)), WAYS::get, store);
    }

    @Test
    void batchesAreWholeAndWhatIsOverIsSpare() {
        Plan.Result r = plan("stick", 5, Map.of());
        assertEquals(Map.of("log", 1L), r.gather());
        assertEquals(3L, r.spare().get("stick"));
        assertEquals(2L, r.batches().get("stick"));
        assertEquals(1L, r.batches().get("plank"));
    }

    @Test
    void theStoreIsUsedFirst() {
        Plan.Result r = plan("stick", 5, Map.of("stick", 2L, "plank", 2L));
        assertTrue(r.gather().isEmpty());
        assertEquals(Map.of("stick", 2L, "plank", 2L), r.used());
        assertEquals(1L, r.spare().get("stick"));
    }

    @Test
    void whatOneGoalMakesOverServesTheNext() {
        Plan.Result r = Plan.work(List.of(new Plan.Goal("plank", 1), new Plan.Goal("plank", 3)), WAYS::get, Map.of());
        assertEquals(Map.of("log", 1L), r.gather());
        assertTrue(r.spare().isEmpty());
    }

    @Test
    void anOptionInStoreIsChosenElseOneThatCanBeMade() {
        assertEquals(1L, plan("torch", 1, Map.of("coal", 1L)).used().get("coal"));
        assertEquals(2L, plan("torch", 1, Map.of()).gather().get("log"), "a log to burn and a log for the stick");
    }

    @Test
    void aRoundOfRecipesEndsInGathering() {
        Map<String, Plan.Way> round = Map.of("block", new Plan.Way("b", List.of(new Plan.Part(List.of("ingot"), 9)), Map.of("block", 1L)),
                "ingot", new Plan.Way("i", List.of(new Plan.Part(List.of("block"), 1)), Map.of("ingot", 9L)));
        Plan.Result r = Plan.work(List.of(new Plan.Goal("ingot", 3)), round::get, Map.of());
        assertEquals(Map.of("ingot", 9L), r.gather());
        Plan.Line line = r.goals().get(0);
        assertEquals("block", line.under().get(0).thing());
        assertNull(line.under().get(0).under().get(0).way());
    }

    @Test
    void hugeAmountsHoldAtTheTopInsteadOfWrapping() {
        Plan.Result r = plan("torch", Long.MAX_VALUE, Map.of("coal", Long.MAX_VALUE, "charcoal", 5L));
        r.gather().values().forEach(n -> assertTrue(n > 0, "never wraps negative"));
        r.batches().values().forEach(n -> assertTrue(n > 0, "never wraps negative"));
        r.spare().values().forEach(n -> assertTrue(n > 0, "never wraps negative"));
        assertEquals(Long.MAX_VALUE / 4 + 1, r.batches().get("torch"));
        Map<String, Plan.Way> deep = Map.of("a", new Plan.Way("a", List.of(new Plan.Part(List.of("b"), Long.MAX_VALUE / 2)), Map.of("a", 1L)),
                "b", new Plan.Way("b", List.of(new Plan.Part(List.of("c"), 3)), Map.of("b", 1L)));
        Plan.Result d = Plan.work(List.of(new Plan.Goal("a", 3)), deep::get, Map.of());
        assertEquals(Long.MAX_VALUE, d.gather().get("c"));
    }

    @Test
    void countsSaturate() {
        assertEquals(Long.MAX_VALUE, Plan.plus(Long.MAX_VALUE, 1));
        assertEquals(Long.MAX_VALUE, Plan.times(Long.MAX_VALUE / 2, 3));
        assertEquals(0, Plan.times(-4, 3));
        assertEquals(12, Plan.times(4, 3));
    }
}
