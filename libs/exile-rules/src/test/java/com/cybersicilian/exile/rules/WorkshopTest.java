package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WorkshopTest {
    private final Pos table = new Pos(0, 64, 0);

    private Workshop.Layout lab() {
        Map<Pos, Set<String>> world = new HashMap<>();
        world.put(new Pos(1, 64, 0), Set.of("tub"));
        world.put(new Pos(2, 64, 0), Set.of("hearth"));
        world.put(new Pos(3, 64, 0), Set.of("heat"));      // a lit fire touching the hearth
        world.put(new Pos(-1, 64, 1), Set.of("storage"));
        world.put(new Pos(9, 64, 0), Set.of("retort"));    // across the room: not joined
        return Workshop.scan(table, world::get, 48);
    }

    @Test
    void appliancesJoinByTouchingInAChain() {
        Workshop.Layout lab = lab();
        assertEquals(4, lab.size());
        assertEquals(Set.of("tub", "hearth", "heat", "storage"), lab.kinds());
    }

    @Test
    void aRecipeNeedsEveryKindAndARingTheSkillReaches() {
        Workshop.Layout lab = lab();
        assertEquals(Workshop.Verdict.OK, Workshop.check(lab, List.of("hearth", "heat"), 3, 3));
        assertEquals(Workshop.Verdict.MISSING_APPLIANCE, Workshop.check(lab, List.of("retort", "heat"), 3, 3));
        assertEquals(Set.of("retort"), Workshop.missing(lab, List.of("retort", "heat")));
        assertEquals(Workshop.Verdict.RING_TOO_SMALL, Workshop.check(lab, List.of("tub"), 4, 3));
    }

    @Test
    void moreKindsWorkFasterDownToAFloor() {
        Workshop.Layout lab = lab();
        Workshop.Layout bare = Workshop.scan(table, p -> null, 48);
        assertEquals(10, Workshop.workSeconds(10, bare, 0.1, 0.5), 1e-9);
        assertEquals(7, Workshop.workSeconds(10, lab, 0.1, 0.5), 1e-9);   // three kinds past the first
        assertEquals(5, Workshop.workSeconds(10, lab, 0.5, 0.5), 1e-9);
        assertTrue(Workshop.workSeconds(10, lab, 0.1, 0.5) < Workshop.workSeconds(10, bare, 0.1, 0.5));
    }
}
