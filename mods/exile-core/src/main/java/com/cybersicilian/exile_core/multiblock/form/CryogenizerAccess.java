package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Directional service views over the cryogenizer's own configured ports. */
final class CryogenizerAccess {
    private CryogenizerAccess() {}

    private static boolean owner(BlockEntity owner, Direction face) {
        if (owner == null || face == null || owner.isRemoved() || owner.getLevel() == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) == owner
                && owner.getClass().getName().equals("com.crist.celestech.criogenia.CriogenizadorBE")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("celestech:cryogenizer");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner, face) || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case FLUID, DRAIN -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner, face)) return null;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        boolean fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
        return "Native " + face.getSerializedName() + " face: fluid capability "
                + (fluid ? "present" : "absent") + "; energy receiver "
                + (energy != null && energy.canReceive() ? "available" : "unavailable")
                + ". Fluid capability presence does not establish input, output, or recipe acceptance. "
                + "Use separate fluid supply and return fittings and configure the native sides.";
    }

    /** Preserve native tank and recipe filters while preventing reverse flow through a fitting. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            public FluidStack getFluidInTank(int tank) { return original.getFluidInTank(tank).copy(); }
            public int getTankCapacity(int tank) { return original.getTankCapacity(tank); }
            public boolean isFluidValid(int tank, FluidStack stack) { return input && original.isFluidValid(tank, stack); }
            public int fill(FluidStack stack, FluidAction action) { return input ? original.fill(stack, action) : 0; }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                return input ? FluidStack.EMPTY : original.drain(stack, action);
            }
            public FluidStack drain(int amount, FluidAction action) {
                return input ? FluidStack.EMPTY : original.drain(amount, action);
            }
        };
    }
}
