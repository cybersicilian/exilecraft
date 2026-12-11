package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Body temperature: a wide comfortable band, and fire, clothes, food and shelter as the cures. */
class BodyHeatTest {
    private static BodyHeat.Inputs bare(double airC) {
        return new BodyHeat.Inputs(airC, 0, false, false, false, false, 1, 1);
    }

    @Test
    void temperateWinterAndDesertShadeAskNothing() {
        assertEquals(0.0, BodyHeat.target(bare(-4)), "a temperate winter is the storms' job, not the body's");
        assertEquals(0.0, BodyHeat.target(bare(30)));
        assertEquals(0.0, BodyHeat.target(bare(10)), "a room pulls toward 10 °C and is comfortable");
    }

    @Test
    void snowyWinterChillsAndDressingCures() {
        assertTrue(BodyHeat.target(bare(-24)) < 0);
        BodyHeat.Inputs dressed = new BodyHeat.Inputs(-24, 5, false, false, false, false, 1, 1);
        assertEquals(0.0, BodyHeat.target(dressed), "five layers keep out a snowy winter");
        BodyHeat.Inputs wet = new BodyHeat.Inputs(-24, 5, false, false, false, true, 1, 1);
        assertTrue(BodyHeat.target(wet) < 0, "wet through, the same clothes do not");
        BodyHeat.Inputs fire = new BodyHeat.Inputs(-30, 0, true, false, false, false, 1, 1);
        assertEquals(0.0, BodyHeat.target(fire), "a fire beside you holds off -30 °C");
    }

    @Test
    void coldPipsSoftenTheStrain() {
        double bare = BodyHeat.target(bare(-30));
        double resisted = BodyHeat.target(new BodyHeat.Inputs(-30, 0, false, false, false, false, 0.5, 1));
        assertEquals(bare / 2, resisted, 1e-9);
    }

    @Test
    void heatComesFromAirLayersAndFire() {
        assertTrue(BodyHeat.target(bare(40)) > 0, "a desert at its cap overheats the bare");
        double armoured = BodyHeat.target(new BodyHeat.Inputs(40, 4, false, false, false, false, 1, 1));
        assertTrue(armoured > BodyHeat.target(bare(40)), "armour makes it worse");
        assertEquals(0.0, BodyHeat.target(new BodyHeat.Inputs(40, 0, false, false, true, true, 1, 1)),
                "a cool drink and a swim bring it back");
    }

    @Test
    void driftAndTells() {
        double s = 0;
        for (int i = 0; i < 200; i++) s = BodyHeat.step(s, bare(-40));
        assertTrue(s <= -BodyHeat.HARM, "a long stay at -40 °C bare freezes");
        assertEquals(1.0, BodyHeat.frost(s), 1e-9);
        BodyHeat.Inputs hearth = new BodyHeat.Inputs(-20, 0, true, false, false, false, 1, 1);
        double thawed = s;
        for (int i = 0; i < 20; i++) thawed = BodyHeat.step(thawed, hearth);
        assertEquals(0.0, BodyHeat.frost(thawed), "forty seconds at a hearth in -20 °C air thaws you");
        assertEquals(0.0, BodyHeat.frost(-0.2), "below the tell, no frost");
        assertTrue(BodyHeat.sweating(0.3) && !BodyHeat.stroke(0.5) && BodyHeat.harmedByHeat(0.95));
    }
}
