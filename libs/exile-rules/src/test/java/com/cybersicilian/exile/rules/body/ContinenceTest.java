package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.body.Continence.Stage;
import org.junit.jupiter.api.Test;

class ContinenceTest {
    static final Continence.Config CFG = Continence.Config.DEFAULTS;

    @Test
    void aDayOfLivingIsAboutOneTrip() {
        Continence c = new Continence();
        c.ate(2000, CFG);
        for (int i = 0; i < 3; i++) c.drank(CFG);
        c.tick(1200, CFG);
        assertEquals(1.0, c.fill(), 0.001);
        assertTrue(c.full());
    }

    @Test
    void stagesRiseWithFillAndOnlyUrgentSlows() {
        assertEquals(Stage.FINE, new Continence(0.59).stage(CFG));
        assertEquals(Stage.NEED, new Continence(0.60).stage(CFG));
        assertEquals(0.0, new Continence(0.70).slowdown(CFG));
        assertEquals(Stage.URGENT, new Continence(0.85).stage(CFG));
        assertEquals(CFG.urgentSlowdown(), new Continence(0.9).slowdown(CFG));
    }

    @Test
    void goingEmptiesTheMeterAndGivesWasteByFill() {
        Continence full = new Continence(1.0);
        assertEquals(4, full.relieve(CFG));
        assertEquals(0.0, full.fill());
        assertEquals(2, new Continence(0.5).relieve(CFG));
        assertEquals(1, new Continence(0.25).relieve(CFG));
    }

    @Test
    void tooLittleToGoGivesNothingButAnAccidentAlwaysGivesSome() {
        Continence low = new Continence(0.1);
        assertEquals(0, low.relieve(CFG));
        assertEquals(0.1, low.fill(), 1e-9);
        assertEquals(1, low.accident(CFG));
        assertEquals(0.0, low.fill());
    }

    @Test
    void fillIsClampedAndIgnoresNegativeInput() {
        Continence c = new Continence(0.95);
        c.ate(100_000, CFG);
        assertEquals(1.0, c.fill());
        Continence d = new Continence(0.3);
        d.ate(-500, CFG);
        d.tick(-10, CFG);
        assertEquals(0.3, d.fill(), 1e-9);
    }
}
