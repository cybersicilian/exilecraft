package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void appliancesInTheSameRoomJoinWithWhatTouchesThem() {
        Map<Pos, Set<String>> world = new HashMap<>();
        world.put(new Pos(1, 64, 0), Set.of("tub"));
        world.put(new Pos(9, 64, 0), Set.of("retort"));    // across the room: joins by the room
        world.put(new Pos(10, 64, 0), Set.of("heat"));     // touching the retort: joins through it
        world.put(new Pos(30, 64, 0), Set.of("still"));    // in another room: not joined
        Workshop.Layout lab = Workshop.scan(table, List.of(new Pos(9, 64, 0), new Pos(5, 64, 0)), world::get, 48);
        assertEquals(Set.of("tub", "retort", "heat"), lab.kinds());
        assertEquals(3, lab.size());
    }

    @Test
    void aRecipeNeedsEveryKindAndPracticeSavesTime() {
        Workshop.Layout lab = lab();
        assertEquals(Workshop.Verdict.OK, Workshop.check(lab, List.of("hearth", "heat")));
        assertEquals(Workshop.Verdict.MISSING_APPLIANCE, Workshop.check(lab, List.of("retort", "heat")));
        assertEquals(Set.of("retort"), Workshop.missing(lab, List.of("retort", "heat")));
        assertEquals(Workshop.Verdict.OK, Workshop.check(lab, List.of("tub")));
        for (int rating : new int[]{2,3,4,5,6,7,8}) {
            double prior = 1.01;
            for (int level : new int[]{1,20,45,70,99}) {
                double now = Workshop.workFactor(rating,level);
                assertTrue(now < prior && now >= .60);
                prior = now;
            }
        }
        assertEquals(1, Workshop.workFactor(8,1));
        assertEquals(.6, Workshop.workFactor(8,99), 1e-8);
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

    @Test
    void worldConditionsOnlyEverSpeedAndNeverCountAsAppliances() {
        Map<Pos, Set<String>> world = new HashMap<>();
        world.put(new Pos(1, 64, 0), Set.of("tub", "@water"));    // a tub touching water
        world.put(new Pos(2, 64, 0), Set.of("hearth"));
        world.put(new Pos(3, 64, 0), Set.of("heat", "@heat/fire"));
        world.put(new Pos(0, 65, 0), Set.of("@vent"));
        Workshop.Layout lab = Workshop.scan(table, world::get, 48);
        List<Workshop.Boost> boosts = List.of(
                new Workshop.Boost("@water", "tub", 0.5, 1),
                new Workshop.Boost("@heat/hot", "heat", 0.75, 1),
                new Workshop.Boost("@vent", null, 1, 0.5));
        assertEquals(0.5, Workshop.timeFactor(lab, List.of("tub"), boosts), 1e-9);
        assertEquals(1, Workshop.timeFactor(lab, List.of("hearth", "heat"), boosts), 1e-9);   // a plain fire: no boost
        assertEquals(0.5, Workshop.smokeFactor(lab, List.of("hearth", "heat"), boosts), 1e-9);
        // the water touches the tub, not the hearth: a hearth recipe gets nothing from it
        assertEquals(1, Workshop.timeFactor(lab, List.of("hearth"), boosts), 1e-9);
        // three appliance kinds (tub, hearth, heat): conditions don't add speed per kind
        assertEquals(10 * (1 - 0.1 * 2), Workshop.workSeconds(10, lab, 0.1, 0.5), 1e-9);
    }

    @Test
    void aBoostThatWouldSlowIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Workshop.Boost("@water", "tub", 1.5, 1));
    }

    @Test
    void aStrokeTakesAShareOffAndALeftBatchStillFinishes() {
        assertEquals(180, Workshop.afterStroke(200, 200, 0.1));
        assertEquals(0, Workshop.afterStroke(10, 200, 0.1));
        assertEquals(200, Workshop.afterStroke(200, 200, 0));
    }
}
