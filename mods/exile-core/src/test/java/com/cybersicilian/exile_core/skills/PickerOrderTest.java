package com.cybersicilian.exile_core.skills;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PickerOrderTest {
    @Test void bracingCanMatchPractice() {
        float expert = HandCosts.effort(true, 0);
        float last = HandCosts.effort(false, 0);
        assertTrue(expert > 0 && last > expert);
        for (int ticks = 1; ticks <= HandCosts.BRACE_TICKS; ticks++) {
            float next = HandCosts.effort(false, ticks);
            assertTrue(next < last && next >= expert);
            last = next;
        }
        assertEquals(expert, last);
        assertEquals(expert, HandCosts.effort(false, Long.MAX_VALUE));
    }

    @Test void recipesAreCandidatesOnceWithOrWithoutPractice() {
        String recipe = "test.recipe";
        String ability = "test.ability";
        try {
            PerkAction.add(ability, "", "", c -> true, c -> true);
            PerkAction.recipe(recipe, "", "", c -> true, c -> true);
            assertEquals(List.of(recipe), PerkAction.candidates(Set.of(), Set.of()));
            assertEquals(List.of(ability, recipe), PerkAction.candidates(Set.of(recipe, ability), Set.of()));
            assertThrows(IllegalArgumentException.class,
                    () -> PerkAction.recipe("feat.test", "", "", c -> true, c -> true));
        } finally {
            PerkAction.actions.remove(ability);
            PerkAction.actions.remove(recipe);
            PerkAction.recipes.remove(recipe);
        }
    }

    @Test void selectedKeysFollowRegistrationOrder() {
        var ids = List.of("test.b", "feat.test.a", "test.c");
        try {
            for (String id : ids) PerkAction.add(id, "", "", c -> true, c -> true);
            assertEquals(ids, PerkAction.candidates(Set.of("test.c","test.b","test.notOwnedAction"), Set.of("test.a")));
            assertEquals(List.of("test.c"), PerkAction.candidates(Set.of("test.c"), Set.of()));
            assertTrue(PerkAction.candidates(Set.of(), Set.of()).isEmpty());
        } finally {
            ids.forEach(PerkAction.actions::remove);
        }
    }
}
