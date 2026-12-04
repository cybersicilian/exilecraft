package com.cybersicilian.exile.rules.wiring;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import org.junit.jupiter.api.Test;

class WiringRulesTest {
    @Test
    void fourColoursEachJoinOnlyThemselves() {
        assertEquals(4, WireColour.values().length);
        for (WireColour a : WireColour.values()) {
            for (WireColour b : WireColour.values()) {
                assertEquals(a == b, a.joins(b), a + " joins " + b);
            }
        }
    }

    @Test
    void idsRoundTrip() {
        for (WireColour c : WireColour.values()) {
            assertEquals(c, WireColour.byId(c.id()).orElseThrow());
        }
        assertEquals("yellow_wire", WireColour.YELLOW.wirePath());
        assertTrue(WireColour.byId("purple").isEmpty());
    }

    @Test
    void energyReadsInJoulesAndWatts() {
        assertEquals("20 MW", EnergyUnits.watts(10_000));
        assertEquals("2 kW", EnergyUnits.watts(1));
        assertEquals("1.23 kJ", EnergyUnits.joules(12.34));
        assertEquals("0 W", EnergyUnits.watts(0));
    }
}
