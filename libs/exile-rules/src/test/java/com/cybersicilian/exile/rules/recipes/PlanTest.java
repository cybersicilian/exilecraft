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
}
