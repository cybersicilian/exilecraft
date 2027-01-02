package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Policy for the pinned Oritech cooler; the caller must recheck it on every live access. */
final class CoolerBlockAccess {
    private CoolerBlockAccess() {}

    private static boolean cooler(BlockEntity owner) {
        return owner != null && !owner.isRemoved() && owner.getLevel() != null
                && owner.getLevel().hasChunkAt(owner.getBlockPos())
                && owner.getLevel().getBlockEntity(owner.getBlockPos()) == owner
                && owner.getClass().getName().equals("rearth.oritech.block.entity.processing.CoolerBlockEntity")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:cooler_block");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!cooler(owner) || face == null || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var connection=level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield connection!=null && connection.canReceive();
            }
            case PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!cooler(owner) || face == null) return "Cooler service unavailable.";
        return "Use Fluid Input for the recipe. Collect solids at Output. An optional Heat Exchanger checks separate supply and return tanks for the power receiver.";
    }

    /** The cooler's single tank is recipe input. Never expose it as a return or drain. */
    static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            private boolean valid(int tank) { return tank >= 0 && tank < original.getTanks(); }
            public FluidStack getFluidInTank(int tank) { return valid(tank) ? original.getFluidInTank(tank).copy() : FluidStack.EMPTY; }
            public int getTankCapacity(int tank) { return valid(tank) ? original.getTankCapacity(tank) : 0; }
            public boolean isFluidValid(int tank, FluidStack stack) { return input && valid(tank) && original.isFluidValid(tank, stack); }
            public int fill(FluidStack stack, FluidAction action) { return input ? original.fill(stack, action) : 0; }
            public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
            public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
        };
    }
}
