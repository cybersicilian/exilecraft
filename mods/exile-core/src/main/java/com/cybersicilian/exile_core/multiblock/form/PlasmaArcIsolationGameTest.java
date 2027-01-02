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

/** Exercises the host wrapper itself; a mounted native fixture is tested separately. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PlasmaArcIsolationGameTest {
    private PlasmaArcIsolationGameTest() {}

    @GameTest(template = "empty", batch = "plasma_arc_isolation")
    public static void protectedGasCannotBeDrainedOrMutatedThroughView(GameTestHelper h) {
        var nativeTank = new FluidTank(1000);
        nativeTank.fill(new FluidStack(Fluids.WATER, 400), FluidAction.EXECUTE);
        var input = PlasmaArcFurnaceAccess.fluids(nativeTank, true);
        var closed = PlasmaArcFurnaceAccess.fluids(nativeTank, false);
        var exposed = input.getFluidInTank(0);
        exposed.shrink(200);
        h.assertTrue(nativeTank.getFluidAmount() == 400, "view mutated protected storage");
        h.assertTrue(input.drain(100, FluidAction.SIMULATE).isEmpty()
                && input.drain(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE).isEmpty(),
                "input exposed a drain");
        h.assertTrue(closed.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 0
                && closed.drain(100, FluidAction.EXECUTE).isEmpty()
                && closed.drain(new FluidStack(Fluids.WATER, 100), FluidAction.SIMULATE).isEmpty(),
                "closed route transferred fluid");
        h.assertTrue(nativeTank.getFluidAmount() == 400, "denied operations changed native storage");
        h.assertTrue(input.fill(new FluidStack(Fluids.WATER, 100), FluidAction.SIMULATE) == 100
                && nativeTank.getFluidAmount() == 400, "simulation changed storage");
        h.assertTrue(input.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 100
                && nativeTank.getFluidAmount() == 500, "permitted fill did not reach storage");
        h.succeed();
    }
}
