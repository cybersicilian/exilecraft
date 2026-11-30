package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Dose falls with the square of the distance and halves through every block; shielding halves three times (#875). */
class RadiationTest {
    @Test
    void inverseSquare() {
        assertEquals(1.0, Radiation.dose(1, 1, 0, 0), 1e-9);
        assertEquals(0.25, Radiation.dose(1, 4, 0, 0), 1e-9, "twice as far, a quarter of the dose");
        assertEquals(1.0, Radiation.dose(1, 0.1, 0, 0), 1e-9, "on top of the source counts as one block away");
        assertEquals(0, Radiation.dose(0, 1, 0, 0), 1e-9);
    }

    @Test
    void wallsHalveAndShieldingHalvesThrice() {
        assertEquals(0.5, Radiation.transmitted(1, 0), 1e-9);
        assertEquals(0.125, Radiation.transmitted(0, 1), 1e-9);
        assertEquals(Radiation.transmitted(3, 0), Radiation.transmitted(0, 1), 1e-9, "one lead block, three stone");
        assertEquals(0.0625, Radiation.dose(1, 1, 1, 1), 1e-9);
        assertEquals(1.0, Radiation.transmitted(-2, -1), 1e-9, "no negative walls");
    }
}
