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

/** Isolated policy boundary; mounted and native behavior have separate fixtures. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CoolerFluidBoundaryGameTest {
    private CoolerFluidBoundaryGameTest() {}

    @GameTest(template = "empty", batch = "cooler_fluid_boundary")
    public static void recipeTankIsInputOnlyAndObservationsAreCopies(GameTestHelper h) {
        var tank = new FluidTank(1000);
        var input = CoolerBlockAccess.fluids(tank, true);
        var forbidden = CoolerBlockAccess.fluids(tank, false);
        var water = new FluidStack(Fluids.WATER, 1000);
        h.assertTrue(input.fill(water, FluidAction.SIMULATE) == 1000 && tank.isEmpty(), "simulation changed tank");
        h.assertTrue(forbidden.fill(water, FluidAction.EXECUTE) == 0 && tank.isEmpty(), "return accepted input");
        h.assertTrue(input.fill(water, FluidAction.EXECUTE) == 1000, "recipe input rejected water");
        var observed = input.getFluidInTank(0);
        observed.shrink(500);
        h.assertTrue(tank.getFluidAmount() == 1000, "observation mutated native storage");
        h.assertTrue(input.drain(1000, FluidAction.EXECUTE).isEmpty()
                && forbidden.drain(water, FluidAction.EXECUTE).isEmpty()
                && tank.getFluidAmount() == 1000, "recipe tank exposed as return");
        h.assertTrue(input.getFluidInTank(-1).isEmpty() && input.getTankCapacity(1) == 0,
                "invalid tank index exposed storage");
        h.succeed();
    }
}
