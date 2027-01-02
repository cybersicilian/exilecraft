package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Directional views of the native PEM capability; the native machine remains authoritative. */
final class PemElectrolyzerAccess {
    private PemElectrolyzerAccess() {}

    private static boolean owner(BlockEntity owner) {
        return owner != null && !owner.isRemoved()
                && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString()
                    .equals("celestech:pem_electrolyzer");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || role == null || owner.getLevel() == null
                || !owner.getLevel().hasChunkAt(owner.getBlockPos())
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
        if (!owner(owner) || face == null) return null;
        return "Use a fluid inlet for water, a drain for hydrogen and oxygen, and a receiver for power. "
                + "Native side configuration must expose each service; separate gases downstream.";
    }

    private static boolean gas(FluidStack stack) {
        if (stack.isEmpty()) return false;
        var id = BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString();
        return id.equals("celestech:hydrogen") || id.equals("celestech:oxygen");
    }

    /** Called inside the live binding, around the actual sided native handler on every operation. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            private boolean outputGas(FluidStack stack) {
                if (stack.isEmpty()) return false;
                var id = BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString();
                return gas(stack) || id.equals("chemlib:hydrogen_fluid") || id.equals("chemlib:oxygen_fluid");
            }
            private boolean visible(FluidStack stack) {
                return input ? !stack.isEmpty() && stack.is(FluidTags.WATER) : outputGas(stack);
            }
            public FluidStack getFluidInTank(int tank) {
                var stack = original.getFluidInTank(tank);
                return visible(stack) ? stack.copy() : FluidStack.EMPTY;
            }
            public int getTankCapacity(int tank) { return original.getTankCapacity(tank); }
            public boolean isFluidValid(int tank, FluidStack stack) {
                return input && !stack.isEmpty() && stack.is(FluidTags.WATER) && original.isFluidValid(tank, stack);
            }
            public int fill(FluidStack stack, FluidAction action) {
                return input && !stack.isEmpty() && stack.is(FluidTags.WATER) ? original.fill(stack, action) : 0;
            }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                if (input || !outputGas(stack)) return FluidStack.EMPTY;
                var quote = original.drain(stack, FluidAction.SIMULATE);
                if (!outputGas(quote) || !FluidStack.isSameFluidSameComponents(stack, quote)
                        || quote.getAmount() > stack.getAmount()) return FluidStack.EMPTY;
                if (action.simulate()) return quote;
                var taken = original.drain(quote.copy(), action);
                return outputGas(taken) && FluidStack.isSameFluidSameComponents(quote, taken)
                        && taken.getAmount() <= quote.getAmount() ? taken : FluidStack.EMPTY;
            }
            public FluidStack drain(int amount, FluidAction action) {
                if (input || amount <= 0) return FluidStack.EMPTY;
                for (int i = 0; i < original.getTanks(); i++) {
                    var stack = original.getFluidInTank(i);
                    if (outputGas(stack)) return drain(stack.copyWithAmount(amount), action);
                }
                return FluidStack.EMPTY;
            }
        };
    }
}
