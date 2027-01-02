package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Direction and native filter contract; this is not a formed-machine test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CryogenizerFluidViewGameTest {
    private CryogenizerFluidViewGameTest() {}

    @GameTest(template = "empty", batch = "cryogenizer_fluid_view")
    public static void filterSimulationAndIsolation(GameTestHelper h) {
        var tank = new FluidTank(1000, s -> s.getFluid() == Fluids.WATER);
        var inlet = CryogenizerAccess.fluids(tank, true);
        var outlet = CryogenizerAccess.fluids(tank, false);
        var water = new FluidStack(Fluids.WATER, 1000);
        var lava = new FluidStack(Fluids.LAVA, 1000);
        h.assertTrue(inlet.isFluidValid(0, water) && !inlet.isFluidValid(0, lava), "native filter lost");
        h.assertTrue(inlet.fill(lava, FluidAction.EXECUTE) == 0, "invalid fluid accepted");
        h.assertTrue(inlet.fill(water, FluidAction.SIMULATE) == 1000 && tank.getFluidAmount() == 0, "simulation mutated tank");
        h.assertTrue(inlet.fill(water, FluidAction.EXECUTE) == 1000, "valid input rejected");
        h.assertTrue(inlet.fill(water, FluidAction.EXECUTE) == 0, "full tank accepted more");
        h.assertTrue(inlet.drain(100, FluidAction.EXECUTE).isEmpty()
                && inlet.drain(water, FluidAction.SIMULATE).isEmpty(), "input drained");
        h.assertTrue(outlet.fill(water, FluidAction.EXECUTE) == 0, "output filled");
        h.assertTrue(outlet.drain(100, FluidAction.SIMULATE).getAmount() == 100 && tank.getFluidAmount() == 1000, "drain simulation mutated tank");
        h.assertTrue(outlet.drain(100, FluidAction.EXECUTE).getAmount() == 100 && tank.getFluidAmount() == 900, "output failed to drain");
        var copy = outlet.getFluidInTank(0);
        copy.setAmount(1);
        h.assertTrue(tank.getFluidAmount() == 900, "view leaked mutable stack");
        h.succeed();
    }
}
