package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import org.junit.jupiter.api.Test;

class MachineUnitsTest {
    @Test void aDialScalesTheNeedleLegendsAndCostWithoutChangingThePoint() {
        var stock = new Point("charge", 1, 10_000, 250, "exile_core.machine.unit.fe", "");
        assertEquals("MJ", MachineUnits.unit(stock).getString());
        assertEquals("0.0001", MachineUnits.number(stock, stock.value(), 1));
        assertEquals("0.025", MachineUnits.number(stock, stock.threshold(), 1));
        assertEquals("1", MachineUnits.number(stock, stock.capacity(), 1));
        assertEquals(1, stock.value());
        assertEquals(250, stock.threshold());
        assertEquals(10_000, stock.capacity());
    }

    @Test void clockAndRateLabelsDoNotAffectNativeSettings() {
        var cycle = Point.cycle(1, 40);
        assertEquals("0.05", MachineUnits.number(cycle, 1, 0));
        assertEquals("0.05 s", MachineUnits.setting(cycle, 1).getString());
        assertEquals("s", MachineUnits.unit(cycle).getString());
        assertEquals("500 mB/s", MachineUnits.scale("exile_core.machine.dial.unit.mb_tick", 25).show(25));
        assertEquals("-40 kW", MachineUnits.scale("exile_core.machine.dial.unit.fe_tick", 20).show(-20));
        assertEquals("200 kJ", MachineUnits.scale("exile_core.deep_bore.panel.unit.kfe", 2).show(2));
    }
}
