package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Narrow the chamber's fitted ports without replacing its native sided handlers. */
final class SupernovaChamberAccess {
    private static final String OWNER = "com.crist.celestech.supernova.CamaraSupernovaBE";

    private SupernovaChamberAccess() {}

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (owner == null || face == null || role == null || owner.isRemoved()
                || owner.getLevel() == null || !OWNER.equals(owner.getClass().getName())) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) != owner) return false;
        return switch (role) {
            case PANEL -> true;
            case INPUT, OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case DRAIN -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (owner == null || face == null || !OWNER.equals(owner.getClass().getName())) return null;
        return "Supply the star, cell and coil through Input. Output collects ejections and released cells. "
                + "Supply electrical power at the receiver. Drain enriched gas separately. "
                + "The chamber controls heat and containment.";
    }

    /** The native chamber's gas is an output; never turn this view into a supply. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        if (original == null || input) return null;
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            public FluidStack getFluidInTank(int tank) { return original.getFluidInTank(tank).copy(); }
            public int getTankCapacity(int tank) { return original.getTankCapacity(tank); }
            public boolean isFluidValid(int tank, FluidStack stack) { return false; }
            public int fill(FluidStack stack, FluidAction action) { return 0; }
            public FluidStack drain(FluidStack stack, FluidAction action) { return original.drain(stack, action); }
            public FluidStack drain(int amount, FluidAction action) { return original.drain(amount, action); }
        };
    }
}
