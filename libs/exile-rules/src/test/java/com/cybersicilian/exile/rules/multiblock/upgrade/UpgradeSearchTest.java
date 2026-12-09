package com.cybersicilian.exile.rules.multiblock.upgrade;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch.Pos;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch.Result;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UpgradeSearchTest {
    private static final Upgrade SPEED = new Upgrade("speed", 2, new UpgradeEffect(0.5, -0.25, 0, 0, 0, false));
    private static final Upgrade EFFICIENCY = new Upgrade("efficiency", 2, new UpgradeEffect(0, 0.5, 0, 0, 0, false));
    private static final Upgrade CAPACITY = new Upgrade("capacity", 2, new UpgradeEffect(0, 0, 1, 0, 0, false));
    private static final Upgrade EXTENDER = new Upgrade("extender", 3, new UpgradeEffect(0, 0, 0, 0, 0, true));
    private static final Set<Pos> ONE = Set.of(new Pos(0, 0, 0));

    private static Result search(Map<Pos, Upgrade> world, int slots, int quality) {
        return UpgradeSearch.search(ONE, slots, quality, world::get);
    }

    @Test
    void touchingUpgradesCountAndSum() {
        Map<Pos, Upgrade> w = Map.of(new Pos(1, 0, 0), SPEED, new Pos(-1, 0, 0), EFFICIENCY);
        Result r = search(w, 4, 1);
        assertEquals(2, r.found().size());
        assertEquals(1, r.count("speed"));
        // speed +0.5 -> 1/1.5 of the time; efficiency +0.5 - 0.25 = +0.25 -> 1/1.25 of the fuel
        assertEquals(1 / 1.5, r.stats().workTime(), 1e-9);
        assertEquals(1 / 1.25, r.stats().fuel(), 1e-9);
        assertEquals(4, r.open().size(), "the other four faces are open slots");
    }

    @Test
    void baseSlotsCapTheCountInAFixedOrder() {
        Map<Pos, Upgrade> w = new HashMap<>();
        for (Pos p : new Pos(0, 0, 0).neighbours()) w.put(p, CAPACITY);
        Result r = search(w, 2, 1);
        assertEquals(2, r.found().size());
        assertEquals(new Pos(0, -1, 0), r.found().get(0).pos(), "bottom first");
        assertEquals(new Pos(0, 0, -1), r.found().get(1).pos(), "then north");
        assertEquals(3.0, r.stats().capacity(), 1e-9, "two capacity upgrades: +2");
        assertEquals(7.0, search(w, 6, 1).stats().capacity(), 1e-9, "six: +6");
    }

    @Test
    void qualitySetsRingsAndExtenders() {
        // a chain east: extender, extender, speed at x = 1, 2, 3
        Map<Pos, Upgrade> w = Map.of(new Pos(1, 0, 0), EXTENDER, new Pos(2, 0, 0), EXTENDER, new Pos(3, 0, 0), SPEED);
        Result q1 = search(w, 4, 1);
        assertEquals(1, q1.found().size(), "quality 1: one extender, so the second is not taken and the speed is out of reach");
        Result q2 = search(w, 4, 2);
        assertEquals(3, q2.found().size(), "quality 2: two extenders, three rings");
        assertEquals(1, q2.count("speed"));
    }

    @Test
    void anExtenderAddsSlots() {
        Map<Pos, Upgrade> w = new HashMap<>();
        w.put(new Pos(1, 0, 0), EXTENDER);
        w.put(new Pos(2, 0, 0), SPEED);
        w.put(new Pos(1, 1, 0), SPEED);
        Result r = search(w, 1, 1);
        assertEquals(3, r.found().size(), "one base slot, plus two from the extender");
    }

    @Test
    void qualityFollowsTheActsAndAveragesOverCores() {
        assertEquals(1, UpgradeSearch.quality(0));
        assertEquals(1, UpgradeSearch.quality(2));
        assertEquals(2, UpgradeSearch.quality(3));
        assertEquals(4, UpgradeSearch.quality(10));
        assertEquals(3, UpgradeSearch.coreQuality(List.of(1, 4, 5), 9), "Oritech averages its cores (rounded down)");
        assertEquals(9, UpgradeSearch.coreQuality(List.of(), 9));
    }

    @Test
    void statsHelpers() {
        UpgradeStats s = UpgradeStats.of(List.of(SPEED.effect(), SPEED.effect()));
        assertEquals(0.5, s.workTime(), 1e-9);
        assertEquals(1.5, s.fuel(), 1e-9, "two speed upgrades cost half again the fuel");
        assertEquals(100, s.ticks(200));
        assertEquals(1, UpgradeStats.NONE.jobs());
        assertEquals(32, UpgradeStats.of(List.of(CAPACITY.effect())).scaled(16));
        assertSame(Result.NONE, UpgradeSearch.search(Set.of(), 4, 1, p -> SPEED));
        assertThrows(IllegalArgumentException.class, () -> new UpgradeEffect(0, 0, 0, 0, 2, false));
    }

    @Test
    void anUpgradeAboveTheMachinesGradeCountsForNothing() {
        Upgrade late = new Upgrade("speed", 7, new UpgradeEffect(0.5, 0, 0, 0, 0, false));
        Upgrade lateExtender = new Upgrade("extender", 7, new UpgradeEffect(0, 0, 0, 0, 0, true));
        Map<Pos, Upgrade> w = Map.of(new Pos(1, 0, 0), late, new Pos(-1, 0, 0), SPEED, new Pos(0, 1, 0), lateExtender,
                new Pos(0, 2, 0), CAPACITY);
        Result low = UpgradeSearch.search(ONE, 4, 3, 2, w::get);
        assertEquals(1, low.found().size(), "only the Act 2 speed upgrade counts on an Act 2 machine");
        assertEquals(1, low.count("speed"));
        assertEquals(3, low.open().size(), "an over-grade upgrade is not an open slot");
        assertEquals(List.of(new Pos(1, 0, 0), new Pos(0, 1, 0)), low.overGrade().stream().map(UpgradeSearch.Found::pos)
                .sorted(java.util.Comparator.comparingInt(Pos::y)).toList(), "the over-grade upgrades it reached are listed, for the why-mark");
        Result lifted = UpgradeSearch.search(ONE, 4, 3, UpgradeSearch.grade(2, List.of(7)), w::get);
        assertEquals(4, lifted.found().size(), "an Act 7 core lifts the grade: both speeds, the extender and what it reaches");
        assertTrue(lifted.overGrade().isEmpty(), "nothing is over a lifted grade");
        assertEquals(4, UpgradeSearch.search(ONE, 4, 3, w::get).found().size(), "the old search skips nothing");
        assertEquals(2, UpgradeSearch.grade(2, List.of()));
        assertEquals(5, UpgradeSearch.grade(1, List.of(3, 5)));
    }
}
