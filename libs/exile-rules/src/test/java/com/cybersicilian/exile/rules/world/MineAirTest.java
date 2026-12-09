package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.world.MineAir.Canary;
import com.cybersicilian.exile.rules.world.MineAir.Face;
import com.cybersicilian.exile.rules.world.MineAir.Flame;
import com.cybersicilian.exile.rules.world.MineAir.Pocket;
import com.cybersicilian.exile.rules.world.MineAir.Rules;
import org.junit.jupiter.api.Test;

class MineAirTest {
    private static final Rules R = Rules.DEFAULT;

    @Test
    void seamsGatherFiredampOnlyWithoutAirflow() {
        Pocket p = MineAir.mined(Pocket.EMPTY, Face.SEAM, 40, false, R);
        assertEquals(3, p.methane(), 1e-9);
        assertEquals(0, p.blackdamp(), 1e-9);
        assertTrue(MineAir.mined(p, Face.SEAM, 40, true, R).empty(), "moving air sweeps the working clean");
        assertTrue(MineAir.mined(Pocket.EMPTY, Face.ROCK, 40, false, R).empty(), "plain rock above the line lets out nothing");
    }

    @Test
    void belowTheLineBothDampsGather() {
        Pocket p = MineAir.mined(Pocket.EMPTY, Face.ROCK, -10, false, R);
        assertEquals(0.5, p.methane(), 1e-9);
        assertEquals(0.25, p.blackdamp(), 1e-9);
    }

    @Test
    void thinsByItsHalfLife() {
        Pocket p = MineAir.thin(new Pocket(8, 4), 600, R);
        assertEquals(4, p.methane(), 1e-9);
        assertEquals(2, p.blackdamp(), 1e-9);
    }

    @Test
    void theFlameTheCanaryAndTheLamp() {
        Pocket gassy = new Pocket(8, 0);
        assertTrue(MineAir.explodes(gassy, R));
        assertEquals(2f, MineAir.blast(gassy, R), 1e-6);
        assertEquals(4f, MineAir.blast(new Pocket(80, 0), R), 1e-6);
        assertFalse(MineAir.explodes(new Pocket(7.9, 0), R));
        assertEquals(Canary.SINGS, MineAir.canary(new Pocket(1, 1), R));
        assertEquals(Canary.QUIET, MineAir.canary(new Pocket(1.5, 1.5), R));
        assertEquals(Flame.BLUE, MineAir.lamp(new Pocket(3, 5), R));
        assertEquals(Flame.LOW, MineAir.lamp(new Pocket(0, 3), R));
        assertEquals(Flame.STEADY, MineAir.lamp(Pocket.EMPTY, R));
    }

    @Test
    void wideRoofsFallUnlessPropped() {
        assertEquals(3, MineAir.span(3, 30), "a long narrow drift is as wide as it is narrow");
        assertEquals(0, MineAir.caveIn(4, false, R));
        assertEquals(0.04, MineAir.caveIn(5, false, R), 1e-9);
        assertEquals(0.3, MineAir.caveIn(40, false, R), 1e-9);
        assertEquals(0, MineAir.caveIn(9, true, R));
    }
}
