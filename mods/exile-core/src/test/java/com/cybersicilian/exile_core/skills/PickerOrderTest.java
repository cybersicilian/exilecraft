package com.cybersicilian.exile_core.skills;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PickerOrderTest {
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
