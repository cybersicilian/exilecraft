package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertEquals(Heat.HEATED, ElectricHeat.heat(true, 25, 0));
        assertEquals(Heat.COLD, ElectricHeat.heat(true, 24, 0));
        assertEquals(Heat.COLD, ElectricHeat.heat(false, ElectricHeat.BUFFER_FE, 0));
        assertEquals(25, ElectricHeat.draw(Heat.HEATED));
        assertEquals(0, ElectricHeat.draw(Heat.COLD));
    }

    @Test
    void aBeamOfAHundredSuperheatsItWithoutTheWire() {
        assertEquals(200_000, ElectricHeat.BEAM_FE_PER_TICK * EnergyUnits.WATTS_PER_FE_PER_TICK);
        assertTrue(ElectricHeat.BEAM_FE_PER_TICK <= 128, "inside one Enderic Laser's stock 128 FE/t beam (256 kW)");
        assertEquals(2_000, ElectricHeat.BEAM_CHARGE_FE);
        assertEquals(Heat.SUPERHEATED, ElectricHeat.heat(true, 0, 100));
        assertEquals(Heat.SUPERHEATED, ElectricHeat.heat(true, ElectricHeat.BUFFER_FE, 100));
        assertEquals(Heat.HEATED, ElectricHeat.heat(true, 25, 99));
        assertEquals(Heat.COLD, ElectricHeat.heat(false, 25, ElectricHeat.BEAM_CHARGE_FE));
        assertEquals(100, ElectricHeat.beamDraw(Heat.SUPERHEATED));
        assertEquals(0, ElectricHeat.draw(Heat.SUPERHEATED));
        assertEquals(0, ElectricHeat.beamDraw(Heat.HEATED));
    }

    @Test
    void aBeamThatStopsLetsItCoolWithinASecond() {
        long charge = ElectricHeat.BEAM_CHARGE_FE;
        int ticks = 0;
        while (ElectricHeat.heat(true, 0, charge) == Heat.SUPERHEATED) {
            charge -= ElectricHeat.beamDraw(Heat.SUPERHEATED);
            ticks++;
        }
        assertEquals(ElectricHeat.BUFFER_TICKS, ticks);
    }

    @Test
    void theBufferTakesOnlyItsRoom() {
        assertEquals(128, ElectricHeat.accept(0, 128));
        assertEquals(20, ElectricHeat.accept(480, 128));
        assertEquals(0, ElectricHeat.accept(500, 128));
        assertEquals(0, ElectricHeat.accept(0, -5));
    }
}
