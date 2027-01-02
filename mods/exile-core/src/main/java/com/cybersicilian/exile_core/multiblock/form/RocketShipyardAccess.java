package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Policy for the pinned CelesTech shipyard's real, sided controller capabilities. */
final class RocketShipyardAccess {
    private static final String OWNER = "com.crist.celestech.astillero.AstilleroBE";
    private static final String BLOCK = "celestech:rocket_shipyard";

    private RocketShipyardAccess() {}

    private static boolean shipyard(BlockEntity owner, Direction face) {
        return owner != null && face != null && face.getAxis().isHorizontal()
                && !owner.isRemoved() && owner.getLevel() != null
                && OWNER.equals(owner.getClass().getName())
                && BLOCK.equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString());
    }

    /** Recheck on each use: native connection configuration can change or withdraw a capability. */
    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!shipyard(owner, face) || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT, OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!shipyard(owner, face)) return "Select a horizontal face of the rocket shipyard controller.";
        return "Stage parts in the 12 material slots. Collect the eight delivery slots through Output. "
                + "Configure each native side, connect power and start assembly at the console. "
                + "Current part recipes use no fluid. Fuel the rocket at the Launch Platform.";
    }

    /** Preserve the native tank's selection and validation while making a fluid hatch input-only. */
    static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            public FluidStack getFluidInTank(int tank) { return original.getFluidInTank(tank).copy(); }
            public int getTankCapacity(int tank) { return original.getTankCapacity(tank); }
            public boolean isFluidValid(int tank, FluidStack stack) { return input && original.isFluidValid(tank, stack); }
            public int fill(FluidStack stack, FluidAction action) { return input ? original.fill(stack, action) : 0; }
            public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
            public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
        };
    }
}
