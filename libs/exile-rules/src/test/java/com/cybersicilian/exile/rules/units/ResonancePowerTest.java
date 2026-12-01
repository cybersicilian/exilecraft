package com.cybersicilian.exile.rules.units;

import static com.cybersicilian.exile.rules.units.ResonancePower.BUFFER_FE;
import static com.cybersicilian.exile.rules.units.ResonancePower.FE_PER_MB;
import static com.cybersicilian.exile.rules.units.ResonancePower.MAX_MB_PER_TICK;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResonancePowerTest {
    @Test
    void burnsUpToTheTickLimit() {
        assertEquals(MAX_MB_PER_TICK, ResonancePower.burn(1000, 0, BUFFER_FE));
        assertEquals(1, ResonancePower.burn(1, 0, BUFFER_FE));
        assertEquals(0, ResonancePower.burn(0, 0, BUFFER_FE));
    }

    @Test
    void aFullBufferBurnsNothing() {
        assertEquals(0, ResonancePower.burn(1000, BUFFER_FE, BUFFER_FE));
        assertEquals(0, ResonancePower.burn(1000, BUFFER_FE - FE_PER_MB + 1, BUFFER_FE)); // no room for a whole mB
        assertEquals(1, ResonancePower.burn(1000, BUFFER_FE - FE_PER_MB, BUFFER_FE));
    }

    @Test
    void neverNegative() {
        assertEquals(0, ResonancePower.burn(-5, 0, BUFFER_FE));
        assertEquals(0, ResonancePower.burn(10, BUFFER_FE + 500, BUFFER_FE));
        assertEquals(0, ResonancePower.fe(-3));
    }

    @Test
    void eachMbIsFiftyFe() {
        assertEquals(FE_PER_MB * 3, ResonancePower.fe(3));
    }

    @Test
    void anArcanaBuildersCoilDrawsMoreFromEachMb() {
        assertEquals(FE_PER_MB, ResonancePower.fePerMb(0));
        assertEquals(65, ResonancePower.fePerMb(0.3));
        assertEquals(FE_PER_MB, ResonancePower.fePerMb(-1), "never less than a plain coil");
        assertEquals(130, ResonancePower.fe(2, ResonancePower.fePerMb(0.3)));
        // Its buffer still never wastes Resonance: room for a whole mB at the richer rate.
        assertEquals(0, ResonancePower.burn(1000, BUFFER_FE - 64, BUFFER_FE, 65));
        assertEquals(1, ResonancePower.burn(1000, BUFFER_FE - 65, BUFFER_FE, 65));
    }
}
