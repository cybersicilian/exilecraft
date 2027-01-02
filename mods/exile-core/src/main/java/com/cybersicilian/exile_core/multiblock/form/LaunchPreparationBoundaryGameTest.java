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

/** Tests the preparation-only fluid view without operating a native platform. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LaunchPreparationBoundaryGameTest {
    private LaunchPreparationBoundaryGameTest() {}

    @GameTest(template="empty", batch="launch_preparation")
    public static void fluidViewCannotDrainOrBypassNativeFilter(GameTestHelper h) {
        var backing = new FluidTank(1000, stack -> stack.getFluid() == Fluids.WATER);
        var input = LaunchPlatformAccess.fluids(backing, true);
        var disabled = LaunchPlatformAccess.fluids(backing, false);
        var water = new FluidStack(Fluids.WATER, 400);
        var lava = new FluidStack(Fluids.LAVA, 100);
        h.assertTrue(input.isFluidValid(0, water) && !input.isFluidValid(0, lava)
                && !disabled.isFluidValid(0, water), "fluid validity did not follow native filter and view");
        h.assertTrue(input.fill(lava, FluidAction.EXECUTE) == 0, "native filter bypassed");
        h.assertTrue(input.fill(water, FluidAction.SIMULATE) == 400 && backing.getFluidAmount() == 0,
                "simulation changed stock");
        h.assertTrue(disabled.fill(water, FluidAction.EXECUTE) == 0, "disabled view filled");
        h.assertTrue(input.fill(water, FluidAction.EXECUTE) == 400, "input did not forward fill");
        h.assertTrue(input.drain(100, FluidAction.EXECUTE).isEmpty()
                && input.drain(water, FluidAction.EXECUTE).isEmpty()
                && disabled.drain(100, FluidAction.EXECUTE).isEmpty(), "view drained stock");
        var visible = input.getFluidInTank(0);
        visible.shrink(100);
        h.assertTrue(backing.getFluidAmount() == 400, "returned stack aliases native stock");
        h.succeed();
    }
}
