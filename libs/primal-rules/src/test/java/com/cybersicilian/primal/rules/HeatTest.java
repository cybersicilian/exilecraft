package com.cybersicilian.primal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HeatTest {
    @Test
    void coolsTowardTheAir() {
        double t = Heat.cooled(1000, 600);
        assertTrue(t < 520 && t > 480, "about half the heat above the air goes in 30 s: " + t);
        assertEquals(1000, Heat.cooled(1000, 0));
        assertTrue(Heat.cooled(1000, 20 * 60 * 10) < Heat.COLD, "ten minutes and it is cold");
    }

    @Test
    void heatsTowardTheFire() {
        double t = Heat.approach(20, 1200, 160, Heat.FIRE_RATE);
        assertTrue(t > 590 && t < 640, "half the gap in 8 s: " + t);
    }

    @Test
    void glowAndTemperBands() {
        assertEquals(Heat.Glow.NONE, Heat.glow(300));
        assertEquals(Heat.Glow.CHERRY, Heat.glow(800));
        assertEquals(Heat.Glow.WHITE, Heat.glow(1300));
        assertEquals(Heat.Temper.NONE, Heat.temper(150));
        assertEquals(Heat.Temper.STRAW, Heat.temper(220));
        assertEquals(Heat.Temper.BLUE, Heat.temper(300));
        assertEquals(Heat.Temper.SPOILED, Heat.temper(400));
    }

    @Test
    void qualityFromMistakesAndTreatment() {
        assertEquals(Quality.MASTERWORK, Quality.ofMistakes(1));
        assertEquals(Quality.FINE, Quality.ofMistakes(4));
        assertEquals(Quality.CRUDE, Quality.ofMistakes(20));
        Quality m = Quality.MASTERWORK;
        assertEquals(m, Quality.treated(m, false, false, Heat.Temper.NONE, Heat.Temper.NONE), "copper needs no quench");
        assertEquals(Quality.SOUND, Quality.treated(m, true, false, Heat.Temper.NONE, Heat.Temper.NONE), "soft steel");
        assertEquals(Quality.CRUDE, Quality.treated(m, true, true, Heat.Temper.NONE, Heat.Temper.NONE), "brittle");
        assertEquals(Quality.FINE, Quality.treated(m, true, true, Heat.Temper.BLUE, Heat.Temper.STRAW), "wrong colour");
        assertEquals(m, Quality.treated(m, true, true, Heat.Temper.STRAW, Heat.Temper.STRAW));
    }
}
