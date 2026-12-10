package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.HeatLevel;
import org.junit.jupiter.api.Test;

class EvaporationTest {
    @Test
    void tallerAndHotterBoilsFaster() {
        assertEquals(0, Evaporation.rate(Evaporation.stages(4), Evaporation.rungs(null)), "a cold hearth boils nothing");
        int small = Evaporation.rate(Evaporation.stages(4), Evaporation.rungs(HeatLevel.HOT));
        int tall = Evaporation.rate(Evaporation.stages(8), Evaporation.rungs(HeatLevel.HOT));
        int hot = Evaporation.rate(Evaporation.stages(4), Evaporation.rungs(HeatLevel.BLAZING));
        assertTrue(tall > small, "taller is faster");
        assertTrue(hot > small, "hotter is faster");
        assertEquals(100, small, "two stages over a heated hearth: a bucket in ten cycles");
        assertEquals(2, Evaporation.stages(4));
        assertEquals(0, Evaporation.stages(1));
    }

    @Test
    void boilingLeavesSaltAndLithium() {
        Evaporation.Boil b = Evaporation.boil(0, 999);
        assertEquals(new Evaporation.Boil(999, 0, 0), b);
        b = Evaporation.boil(b.boiled(), 1);
        assertEquals(new Evaporation.Boil(1000, 1, 0), b, "a bucket boiled gives its salt back");
        b = Evaporation.boil(b.boiled(), 3000);
        assertEquals(new Evaporation.Boil(0, 3, 1), b, "four buckets give a lithium");
        assertEquals(new Evaporation.Boil(500, 8, 2), Evaporation.boil(500, 8000));
    }

    @Test
    void nothingIsLostOverManyCycles() {
        int boiled = 0, salt = 0, lithium = 0;
        int rate = Evaporation.rate(Evaporation.stages(6), Evaporation.rungs(HeatLevel.FIRE));
        for (int i = 0; i < 400; i++) {
            Evaporation.Boil b = Evaporation.boil(boiled, rate);
            boiled = b.boiled();
            salt += b.salt();
            lithium += b.lithium();
        }
        int total = 400 * rate;
        assertEquals(total / Evaporation.SALT_MB, salt);
        assertEquals(total / Evaporation.LITHIUM_MB, lithium);
        assertEquals(total % Evaporation.LITHIUM_MB, boiled);
    }
}
