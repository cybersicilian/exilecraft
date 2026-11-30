package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.PowerUnits;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PowerUnitsTest {
    @Test
    void feAndWattsConvertAtThePackRate() {
        assertEquals(2_000, PowerUnits.wattsFromFePerTick(1), 1e-9, "1 FE/t = 100 J x 20 t/s");
        assertEquals(72, PowerUnits.fePerTickFromWatts(144_000), 1e-9, "the alternator's 144 kW");
        assertEquals(400, PowerUnits.feOver(40_000, 20), 1e-9, "a constructor's 40 kW for one second");
        assertEquals(40_000, PowerUnits.fromSatisfactoryMw(4), 1e-9, "1 Satisfactory MW = 10 kW");
    }

    @Test
    void readoutsUseAnSiPrefixAndThreeFigures() {
        assertEquals("40.0 kW", PowerUnits.watts(40_000));
        assertEquals("144 kW", PowerUnits.watts(144_000));
        assertEquals("2.00 MW", PowerUnits.watts(2_000_000));
        assertEquals("1.00 kW", PowerUnits.watts(999.6), "rounding carries into the next prefix");
        assertEquals("512 W", PowerUnits.watts(512));
        assertEquals("0.500 W", PowerUnits.watts(0.5));
        assertEquals("0 W", PowerUnits.watts(0));
        assertEquals("2.00 MJ", PowerUnits.joules(2_000_000));
    }
}
