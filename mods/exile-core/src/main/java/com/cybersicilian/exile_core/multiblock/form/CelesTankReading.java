package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A fresh, read-only sample of the requested native tank face. */
final class CelesTankReading {
    private CelesTankReading() {}

    static String read(ServerLevel level, BlockPos at, Direction side, String label) {
        if (level == null || at == null || side == null || !level.hasChunkAt(at) || level.getBlockEntity(at) == null) return null;
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
        return format(label, handler);
    }

    static String format(String label, IFluidHandler handler) {
        if (handler == null || handler.getTanks() != 1) return null;
        int capacity = handler.getTankCapacity(0);
        FluidStack fluid = handler.getFluidInTank(0);
        if (capacity <= 0 || fluid == null || fluid.getAmount() < 0 || fluid.getAmount() > capacity) return null;
        String contents = fluid.isEmpty() ? "empty" : BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
        return label + ": " + contents + " " + fluid.getAmount() + " / " + capacity + " mB";
    }
}
