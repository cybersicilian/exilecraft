package com.cybersicilian.exile_core.recipes.page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GridPlanTest {
    private static final List<String> WOOD = List.of("oak", "birch");
    private static final List<String> OAK = List.of("oak");
    private static final Map<String, Integer> LIMITS = Map.of("oak", 64, "birch", 64);

    @Test void leavesTheOnlyOakForAnExactCell() {
        var plan = GridPlan.choose(List.of(WOOD, OAK), Map.of("oak", 1), Map.of("birch", 1), LIMITS, 64);
        assertEquals(List.of("birch", "oak"), plan.choices());
        assertEquals(1, plan.sets());
    }

    @Test void combinesSourcesWithoutDoubleCountingOrMixingACell() {
        assertEquals(2, GridPlan.choose(List.of(OAK, OAK), Map.of("oak", 1), Map.of("oak", 4), LIMITS, 64).sets());
        assertEquals(3, GridPlan.choose(List.of(WOOD), Map.of("oak", 3), Map.of("birch", 2), LIMITS, 64).sets());
        assertEquals(0, GridPlan.choose(List.of(OAK, OAK), Map.of(), Map.of("oak", 1), LIMITS, 64).sets());
    }

    @Test void prefersCarriedAndRespectsTheStackLimit() {
        assertEquals(List.of("birch"), GridPlan.choose(List.of(WOOD), Map.of("birch", 1),
                Map.of("oak", 20), LIMITS, 1).choices());
        assertEquals(16, GridPlan.choose(List.of(OAK), Map.of(), Map.of("oak", 40), Map.of("oak", 16), 64).sets());
    }
}
