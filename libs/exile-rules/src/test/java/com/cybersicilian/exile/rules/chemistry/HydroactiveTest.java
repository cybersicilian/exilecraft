package com.cybersicilian.exile.rules.chemistry;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.chemistry.Hydroactive.Reaction;
import com.cybersicilian.exile.rules.chemistry.Hydroactive.Wet;
import org.junit.jupiter.api.Test;

class HydroactiveTest {
    static final int LI = 1, NA = 2, K = 3, CS = 5;

    @Test
    void dryMetalIsSafe() {
        for (int v = 1; v <= Hydroactive.MAX_VIGOUR; v++) {
            assertEquals(0, Hydroactive.chancePerSecond(v, Wet.DRY));
            assertEquals(0, Hydroactive.carriedHarm(v, 64, Wet.DRY));
            assertEquals(0, Hydroactive.carriedLoss(64, Wet.DRY));
        }
    }

    @Test
    void sodiumInWaterGoesAtOnceAndRainTakesLonger() {
        assertEquals(1, Hydroactive.chancePerSecond(NA, Wet.WATER));
        assertEquals(0.5, Hydroactive.chancePerSecond(LI, Wet.WATER), 1e-9);
        assertEquals(0.2, Hydroactive.chancePerSecond(NA, Wet.RAIN), 1e-9);
        assertTrue(Hydroactive.chancePerSecond(K, Wet.RAIN) > Hydroactive.chancePerSecond(NA, Wet.RAIN));
        assertEquals(1, Hydroactive.chancePerSecond(CS, Wet.RAIN));
    }

    @Test
    void lithiumOnlyBurnsAndSodiumBursts() {
        Reaction li = Hydroactive.dropped(LI, 64);
        assertEquals(0, li.blast());
        assertTrue(li.fire() && li.happens());
        Reaction na = Hydroactive.dropped(NA, 1);
        assertEquals(0.5f, na.blast(), 1e-6);
        assertTrue(na.fire());
        assertEquals(2f, Hydroactive.dropped(NA, 16).blast(), 1e-6);
        assertTrue(Hydroactive.dropped(K, 1).blast() > na.blast(), "potassium goes harder");
        assertEquals(Hydroactive.MAX_BLAST, Hydroactive.dropped(CS, 64).blast(), 1e-6);
        assertFalse(Hydroactive.dropped(NA, 0).happens());
    }

    @Test
    void aPocketIsWetOnlyInWater() {
        assertEquals(0, Hydroactive.carriedHarm(NA, 16, Wet.RAIN));
        assertEquals(1f, Hydroactive.carriedHarm(NA, 1, Wet.WATER), 1e-6);
        assertEquals(Hydroactive.MAX_HARM, Hydroactive.carriedHarm(K, 64, Wet.WATER), 1e-6);
        assertEquals(1, Hydroactive.carriedLoss(1, Wet.WATER));
        assertEquals(16, Hydroactive.carriedLoss(64, Wet.WATER));
        assertEquals(2, Hydroactive.carriedLoss(5, Wet.WATER));
    }

    @Test
    void vigourIsBounded() {
        assertThrows(IllegalArgumentException.class, () -> Hydroactive.dropped(0, 1));
        assertThrows(IllegalArgumentException.class, () -> Hydroactive.chancePerSecond(6, Wet.WATER));
    }
}
