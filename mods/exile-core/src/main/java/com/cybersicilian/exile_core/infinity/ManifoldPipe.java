package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The input pipe fills the actual tank behind the outlet of the other end. */
record ManifoldPipe(FormedMachine machine) implements IFluidHandler {
    private FormedFluidFaces.Tank destination() {
        var other = DimensionalManifold.partner(machine);
        return other == null ? null : new FormedFluidFaces.Tank(other, "fluid", 8_000, f -> true, FormedFluidFaces.Way.IN);
    }

    @Override public int getTanks() { return 1; }
    @Override public int getTankCapacity(int tank) { return 8_000; }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return destination() != null; }
    @Override public FluidStack getFluidInTank(int tank) {
        var target = destination();
        return target == null ? FluidStack.EMPTY : target.getFluidInTank(tank);
    }
    @Override public int fill(FluidStack stack, FluidAction action) {
        var target = destination();
        return target == null ? 0 : target.fill(stack, action);
    }
    @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
    @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
}
