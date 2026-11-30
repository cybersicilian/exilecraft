package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EnergyUnitsTest {
    @Test
    void coalIsFourMegajoulesAtFiftyKilowatts() {
        assertEquals("4 MJ", EnergyUnits.burnTicks(1600));
        assertEquals("50 kW", EnergyUnits.burner());
        // 4 MJ at 50 kW is 80 s, the vanilla furnace's 1600 ticks
        assertEquals(1600, EnergyUnits.burnTicksOf(4_000_000));
        assertEquals(80.0, 4_000_000.0 / EnergyUnits.BURNER_WATTS);
    }

    @Test
    void theOtherScales() {
        assertEquals("12.5 kJ", EnergyUnits.joules(125));
        assertEquals("20 kW", EnergyUnits.watts(10));
        assertEquals("2.56 kW", EnergyUnits.stress(256));
        assertEquals("250 J", EnergyUnits.burnTicks(0.1));
        assertEquals(4184, EnergyUnits.JOULES_PER_CALORIE);
    }
}
