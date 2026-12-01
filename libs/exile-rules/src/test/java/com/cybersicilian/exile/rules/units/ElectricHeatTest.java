package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile.rules.units.ElectricHeat.Heat;
import org.junit.jupiter.api.Test;

class ElectricHeatTest {
    @Test
    void itDrawsABurnersPower() {
        assertEquals(25, ElectricHeat.WIRE_FE_PER_TICK);
        assertEquals(EnergyUnits.BURNER_WATTS, ElectricHeat.WIRE_FE_PER_TICK * EnergyUnits.WATTS_PER_FE_PER_TICK);
        assertEquals(500, ElectricHeat.BUFFER_FE);
    }

    @Test
    void itIsHeatedOnlyWhileUsedAndPaid() {
        assertEquals(Heat.HEATED, ElectricHeat.heat(true, 25));
        assertEquals(Heat.COLD, ElectricHeat.heat(true, 24));
        assertEquals(Heat.COLD, ElectricHeat.heat(false, ElectricHeat.BUFFER_FE));
        assertEquals(25, ElectricHeat.draw(Heat.HEATED));
        assertEquals(0, ElectricHeat.draw(Heat.COLD));
    }

    @Test
    void theBufferTakesOnlyItsRoom() {
        assertEquals(128, ElectricHeat.accept(0, 128));
        assertEquals(20, ElectricHeat.accept(480, 128));
        assertEquals(0, ElectricHeat.accept(500, 128));
        assertEquals(0, ElectricHeat.accept(0, -5));
    }
}
