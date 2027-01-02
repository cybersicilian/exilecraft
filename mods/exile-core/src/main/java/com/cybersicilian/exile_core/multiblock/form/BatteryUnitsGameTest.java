package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** FE capability values must be converted before the joule formatter. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BatteryUnitsGameTest {
    private BatteryUnitsGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void convertsFeWithoutIntegerOverflow(GameTestHelper h) {
        h.assertTrue(BatteryReadout.format(1, 2).equals("Energy " + GaugeScale.energy(100L, 200L)), "FE to J");
        h.assertTrue(BatteryReadout.format(0, Integer.MAX_VALUE).equals(
                "Energy " + GaugeScale.energy(0L, 214748364700L)), "large capacity");
        h.succeed();
    }
}
