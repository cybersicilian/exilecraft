package com.cybersicilian.exile.rules.commission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BriefTest {
    private static final Brief KITCHEN = new Brief("kitchen", 6.0, 1, 0, Map.of("stove", 1, "seat", 2),
            List.of("minecraft:smoker"));

    @Test
    void aRoomThatMeetsTheBriefFallsShortOfNothing() {
        Brief.Room good = new Brief.Room("kitchen", 9.5, 2, 12, Map.of("stove", 1, "seat", 3), Set.of("minecraft:smoker"));
        assertTrue(KITCHEN.shortfalls(good).isEmpty());
    }

    @Test
    void eachShortfallIsNamedInOrder() {
        Brief.Room poor = new Brief.Room("bedroom", 3.0, 0, 12, Map.of("seat", 1), Set.of());
        assertEquals(List.of(new Brief.Shortfall.WrongRoom("kitchen"), new Brief.Shortfall.LowScore(6.0, 3.0),
                new Brief.Shortfall.FewWindows(1), new Brief.Shortfall.LacksFurniture("seat", 2),
                new Brief.Shortfall.LacksFurniture("stove", 1), new Brief.Shortfall.LacksWork("minecraft:smoker")),
                KITCHEN.shortfalls(poor));
    }

    @Test
    void anyRoomTypeAndNoLightAskAreFree() {
        Brief any = new Brief(Brief.ANY, 0, 0, 0, Map.of(), List.of());
        assertTrue(any.shortfalls(new Brief.Room("unknown", 0, 0, 0, Map.of(), Set.of())).isEmpty());
    }
}
