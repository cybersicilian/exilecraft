package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.belt.BeltBody;
import org.junit.jupiter.api.Test;

/** The four belt bodies (#2392) match the factory engine's: caps, cargo and seal. */
class BeltBodyTest {
    @Test
    void capsRiseByAct() {
        assertEquals(64, BeltBody.KELP.capRpm());
        assertEquals(128, BeltBody.BRASS_LACED.capRpm());
        assertEquals(256, BeltBody.STEEL_MESH.capRpm());
        assertEquals(256, BeltBody.SEALED.capRpm());
        assertEquals(64 / 480f, BeltBody.KELP.clamp(256 / 480f), 1e-6);
        assertEquals(-128 / 480f, BeltBody.BRASS_LACED.clamp(-200 / 480f), 1e-6);
        assertEquals(10 / 480f, BeltBody.STEEL_MESH.clamp(10 / 480f), 1e-6);
    }

    @Test
    void onlyMeshCarriesStacksAndOnlySealedSeals() {
        assertEquals(1, BeltBody.KELP.takes(16));
        assertEquals(1, BeltBody.BRASS_LACED.takes(64));
        assertEquals(16, BeltBody.STEEL_MESH.takes(16));
        assertEquals(0, BeltBody.KELP.takes(0));
        assertTrue(BeltBody.SEALED.sealed());
        assertFalse(BeltBody.STEEL_MESH.sealed());
        assertEquals(BeltBody.BRASS_LACED, BeltBody.byId("brass_laced").orElseThrow());
    }

    @Test
    void onlySteelBodiesCarryHotMetal() {
        assertFalse(BeltBody.KELP.carriesHot());
        assertFalse(BeltBody.BRASS_LACED.carriesHot());
        assertTrue(BeltBody.STEEL_MESH.carriesHot());
        assertTrue(BeltBody.SEALED.carriesHot());
    }
}
