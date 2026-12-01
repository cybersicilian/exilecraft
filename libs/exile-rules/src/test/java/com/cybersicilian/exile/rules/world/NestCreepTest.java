package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NestCreepTest {
    @Test
    void blightColumnsStayInTheDisc() {
        Random rng = new Random(7);
        for (int i = 0; i < 2000; i++) {
            int[] c = NestCreep.column(10, rng.nextDouble(), rng.nextDouble());
            assertTrue(c[0] * c[0] + c[1] * c[1] <= 11 * 11, "rounding may reach a block past the radius, no further");
        }
        assertArrayEquals(new int[] {0, 0}, NestCreep.column(10, 0, 0.3));
    }

    @Test
    void creepsAboutOncePerItsMinutes() {
        assertEquals(30.0 / 1200, NestCreep.chance(30, 20), 1e-12);
        assertEquals(0, NestCreep.chance(30, 0), "0 minutes: off");
        assertEquals(1, NestCreep.chance(600, 1), "never past certain");
    }

    @Test
    void theNextNestGoesAStepTowardThePolluter() {
        int[] s = NestCreep.spot(0, 0, 200, 0, 20, 48, 0).orElseThrow();
        assertArrayEquals(new int[] {20, 0}, s);
        int[] diag = NestCreep.spot(100, 100, 0, 0, 20, 48, 0).orElseThrow();
        assertTrue(Math.hypot(diag[0], diag[1]) < Math.hypot(100, 100), "closer to the factory than the nest was");
        assertEquals(20, Math.hypot(diag[0] - 100, diag[1] - 100), 1.0);
    }

    @Test
    void aWobbleBendsTheLineButKeepsTheStep() {
        int[] s = NestCreep.spot(0, 0, 200, 0, 20, 48, Math.PI / 6).orElseThrow();
        assertEquals(20, Math.hypot(s[0], s[1]), 1.0);
        assertTrue(s[1] > 0, "turned off the straight line");
        assertTrue(s[0] > 0, "still toward the polluter");
    }

    @Test
    void nestsHaltAtTheFactorysEdge() {
        assertEquals(Optional.empty(), NestCreep.spot(0, 0, 60, 0, 20, 48, 0), "a step would land inside the stop line");
        assertTrue(NestCreep.spot(0, 0, 69, 0, 20, 48, 0).isPresent());
        assertEquals(Optional.empty(), NestCreep.spot(0, 0, 0, 0, 20, 0, 0), "on top of it already");
        assertEquals(Optional.empty(), NestCreep.spot(0, 0, 500, 0, 0, 48, 0), "no step: no creep");
    }

    @Test
    void neverInsideTheSpawnRing() {
        assertFalse(NestCreep.farFromSpawn(2999, 0, 0, 0, 3000));
        assertTrue(NestCreep.farFromSpawn(3000, 0, 0, 0, 3000));
        assertTrue(NestCreep.farFromSpawn(2200, 2200, 0, 0, 3000));
    }
}
