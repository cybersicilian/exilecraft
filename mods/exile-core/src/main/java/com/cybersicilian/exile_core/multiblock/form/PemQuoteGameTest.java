package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class PemQuoteGameTest {
    private PemQuoteGameTest() {}

    @GameTest(template="empty", batch="cx_pem")
    public static void partialQuoteConservesOutput(GameTestHelper h) {
        var gas = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("chemlib:hydrogen_fluid")).orElseThrow();
        var hydrogen = new FluidStack(gas, 100);
        int[] stored = {100};
        int[] executedRequest = {0};
        var nativeHandler = new IFluidHandler() {
            public int getTanks() { return 2; }
            public FluidStack getFluidInTank(int tank) { return tank == 0 ? new FluidStack(Fluids.WATER, 100) : hydrogen.copyWithAmount(stored[0]); }
            public int getTankCapacity(int tank) { return 1000; }
            public boolean isFluidValid(int tank, FluidStack fluid) { return false; }
            public int fill(FluidStack fluid, FluidAction action) { return 0; }
            public FluidStack drain(FluidStack request, FluidAction action) {
                if (!FluidStack.isSameFluidSameComponents(request, hydrogen)) return FluidStack.EMPTY;
                int amount = Math.min(stored[0], action.simulate() ? Math.min(request.getAmount(), 40) : request.getAmount());
                if (action.execute()) { executedRequest[0] = request.getAmount(); stored[0] -= amount; }
                return hydrogen.copyWithAmount(amount);
            }
            public FluidStack drain(int amount, FluidAction action) { return drain(hydrogen.copyWithAmount(amount), action); }
        };
        var output = PemElectrolyzerAccess.fluids(nativeHandler, false);
        var input = PemElectrolyzerAccess.fluids(nativeHandler, true);
        h.assertTrue(output.getFluidInTank(0).isEmpty() && !output.getFluidInTank(1).isEmpty()
                && output.drain(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE).isEmpty()
                && input.drain(hydrogen, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "Direction or gas filter failed");
        var quote = output.drain(hydrogen, IFluidHandler.FluidAction.SIMULATE);
        h.assertTrue(quote.getAmount() == 40 && stored[0] == 100, "Simulation changed storage or quote");
        var taken = output.drain(hydrogen, IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(executedRequest[0] == 40 && FluidStack.isSameFluidSameComponents(taken, hydrogen)
                && taken.getAmount() == 40 && stored[0] == 60, "Typed drain did not conserve quoted gas");
        var next = output.drain(100, IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(executedRequest[0] == 40 && next.getAmount() == 40 && stored[0] == 20,
                "Amount-only drain did not conserve quoted gas");
        h.succeed();
    }
}
