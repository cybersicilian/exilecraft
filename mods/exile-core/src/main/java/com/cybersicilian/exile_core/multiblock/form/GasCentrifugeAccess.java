package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Directional manifold policy; the native sided capability remains authoritative. */
final class GasCentrifugeAccess {
    private GasCentrifugeAccess() {}

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!compatible(owner) || face == null || role == null || owner.isRemoved()
                || owner.getLevel() == null || !owner.getLevel().hasChunkAt(owner.getBlockPos())
                || owner.getLevel().getBlockEntity(owner.getBlockPos()) != owner) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case FLUID, DRAIN -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            case PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!compatible(owner) || face == null) return null;
        return "Connect feed to a fluid hatch and products to a drain hatch; native side configuration and tank filters still apply. A full product tank can stop separation.";
    }

    private static boolean compatible(BlockEntity owner) {
        return owner != null && owner.getClass().getName().equals("com.crist.celestech.criogenia.CentrifugadoraBE")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("celestech:gas_centrifuge");
    }

    /** Narrow only direction; never unwrap or bypass the native side's tank and permission filters. */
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
