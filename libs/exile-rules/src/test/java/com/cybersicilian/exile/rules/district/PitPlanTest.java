package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PitPlanTest {
    private static long key(int x, int y, int z) {
        return ((long) x << 40) ^ ((long) (y & 0xFFFF) << 20) ^ (z & 0xFFFFF);
    }

    @Test
    void depthIsCappedByTheRingsTheRectangleHas() {
        assertEquals(4, PitPlan.maxDepth(9, 9));
        assertEquals(3, PitPlan.maxDepth(7, 12));
        int deepest = PitPlan.plan(0, 0, 8, 8, 6).stream().filter(s -> !s.ramp()).mapToInt(PitPlan.Step::layer).max().orElse(-1);
        assertEquals(3, deepest, "a 9x9 pit asked for 6 stops at 4 benches (layers 0-3)");
    }

    @Test
    void benchesStepInAndTheRimStands() {
        List<PitPlan.Step> steps = PitPlan.plan(0, 0, 8, 8, 4);
        Set<Long> dug = new HashSet<>();
        for (PitPlan.Step s : steps) if (!s.ramp()) dug.add(key(s.x(), s.layer(), s.z()));
        assertTrue(dug.contains(key(4, 3, 4)), "the middle is dug to the bottom");
        assertFalse(dug.contains(key(1, 1, 4)) && !isRamp(steps, 1, 1, 4), "ring 1 is dug only through layer 0");
        assertTrue(dug.contains(key(1, 0, 4)));
        long rim = steps.stream().filter(s -> !s.ramp() && PitPlan.ring(0, 0, 8, 8, s.x(), s.z()) == 0).count();
        assertEquals(PitPlan.RAMP, rim, "only the rim's ramp stretch is dug at the rim");
    }

    private static boolean isRamp(List<PitPlan.Step> steps, int x, int layer, int z) {
        return steps.stream().anyMatch(s -> s.ramp() && s.x() == x && s.layer() == layer && s.z() == z);
    }

    @Test
    void theRampIsAClosedSpiralFromTheRimToTheBottom() {
        List<PitPlan.Step> ramp = PitPlan.plan(0, 0, 8, 8, 4).stream().filter(PitPlan.Step::ramp).toList();
        assertEquals(4 * PitPlan.RAMP, ramp.size(), "one stretch per bench");
        for (int r = 0; r < 4; r++) {
            List<PitPlan.Step> stretch = ramp.subList(r * PitPlan.RAMP, (r + 1) * PitPlan.RAMP);
            for (int k = 0; k < PitPlan.RAMP; k++) {
                PitPlan.Step s = stretch.get(k);
                assertEquals(r, PitPlan.ring(0, 0, 8, 8, s.x(), s.z()), "stretch " + r + " lies on its ring");
                assertEquals(r, s.layer(), "and replaces that ring's floor block");
                assertEquals(k, s.part());
                if (k > 0) {
                    PitPlan.Step prev = stretch.get(k - 1);
                    assertEquals(1, Math.abs(prev.x() - s.x()) + Math.abs(prev.z() - s.z()), "each cell follows the last");
                }
            }
            if (r > 0) {
                PitPlan.Step low = ramp.get(r * PitPlan.RAMP - 1), next = stretch.get(0);
                assertTrue(Math.max(Math.abs(low.x() - next.x()), Math.abs(low.z() - next.z())) <= 1,
                        "the next stretch starts beside the last one's low end");
            }
        }
    }

    @Test
    void noDugCellSitsUnderARamp() {
        List<PitPlan.Step> steps = PitPlan.plan(-3, 10, 7, 20, 5);
        Set<Long> dug = new HashSet<>();
        for (PitPlan.Step s : steps) if (!s.ramp()) dug.add(key(s.x(), s.layer(), s.z()));
        for (PitPlan.Step s : steps) {
            if (s.ramp()) assertFalse(dug.contains(key(s.x(), s.layer() + 1, s.z())), "the block under a ramp unit stays: " + s);
        }
    }

    @Test
    void eachRampCellIsDugBeforeItsUnitAndAfterTheBenchAbove() {
        List<PitPlan.Step> steps = PitPlan.plan(0, 0, 6, 6, 3);
        for (int i = 0; i < steps.size(); i++) {
            PitPlan.Step s = steps.get(i);
            if (!s.ramp()) continue;
            boolean dugFirst = false;
            for (int j = 0; j < i; j++) {
                PitPlan.Step t = steps.get(j);
                if (!t.ramp() && t.x() == s.x() && t.z() == s.z() && t.layer() == s.layer()) dugFirst = true;
            }
            assertTrue(dugFirst, "a ramp cell is dug before its unit goes in: " + s);
        }
    }

    @Test void aSmallCrewReachesStoneBeforeStrippingTheWholeSurface() {
        var order = PitPlan.faces(-8, -6, 8, 6, 6);
        assertTrue(order.subList(0, 70).stream().anyMatch(s -> s.layer() >= 2));
        assertEquals(order, PitPlan.faces(8, 6, -8, -6, 6));
        var visited = new HashSet<Long>();
        for (var step : order) {
            assertFalse(step.ramp());
            assertTrue(PitPlan.ring(-8, -6, 8, 6, step.x(), step.z()) > step.layer());
            if (step.layer() > 0) assertTrue(visited.contains(key(step.x(), step.layer() - 1, step.z())));
            assertTrue(visited.add(key(step.x(), step.layer(), step.z())));
        }
        var expected = new HashSet<Long>();
        for (var step : PitPlan.plan(-8, -6, 8, 6, 6))
            if (!step.ramp() && PitPlan.ring(-8, -6, 8, 6, step.x(), step.z()) > step.layer())
                expected.add(key(step.x(), step.layer(), step.z()));
        assertEquals(expected, visited);
    }
}
