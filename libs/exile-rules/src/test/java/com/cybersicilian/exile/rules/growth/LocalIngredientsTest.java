package com.cybersicilian.exile.rules.growth;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalIngredientsTest {
    private final List<String> logs = List.of("oak", "birch");
    private final List<String> planks = List.of("oak_boards", "birch_boards");

    @Test void aWorkshopCanUseTwoDifferentLogsAndChooseBoardsItCanActuallyMake() {
        Map<String, Long> stores = Map.of("oak", 1L, "birch", 1L, "cord", 1L);
        var recipe = Commission.ingredients(List.of(logs, logs, planks, List.of("cord")), 1,
                id -> stores.getOrDefault(id, 0L), "birch_boards"::equals).orElseThrow();
        assertEquals(Map.of("oak", 1, "birch", 1, "cord", 1, "birch_boards", 1), recipe.inputs());
        assertTrue(Commission.craft(Map.of("bench", 1), Map.of("bench", recipe), stores, 1).isEmpty());
    }

    @Test void missingModIngredientCannotBecomeAFreeInput() {
        assertEquals(Optional.empty(), Commission.ingredients(List.of(logs, List.of()), 1, id -> 100, id -> false));
        assertEquals(Optional.empty(), Commission.ingredients(List.of(), 1, id -> 100, id -> false));
        assertEquals(Optional.empty(), Commission.ingredients(List.of(logs), 0, id -> 100, id -> false));
    }

    @Test void stockedIngredientsComeBeforeCraftableOnes() {
        var recipe = Commission.ingredients(List.of(planks, planks), 2,
                id -> id.equals("birch_boards") ? 3 : 0, id -> true).orElseThrow();
        assertEquals(Map.of("birch_boards", 2), recipe.inputs());
    }
}
