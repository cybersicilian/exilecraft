package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Controller-side policy for the pinned Oritech refinery. The caller must re-query
 * the real sided capability and apply its live permission and rate gates on every call. */
final class RefineryBlockAccess {
    private RefineryBlockAccess() {}

    private static boolean owner(BlockEntity owner) {
        return owner != null && !owner.isRemoved()
                && owner.getClass().getName().equals("rearth.oritech.block.entity.processing.RefineryBlockEntity")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:refinery_block");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || role == null) return false;
        return switch (role) {
            case INPUT, OUTPUT, FLUID, DRAIN, RECEIVER, PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner) || face == null) return "Refinery controller or side unavailable.";
        return "Controller: item intake and output, fluid intake and base fraction, and power. "
                + "Additional fractions use the native refinery modules above the controller; connect those modules directly.";
    }

    /** Preserve the native slot indices while limiting each fitting to its intended slot. */
    public static IItemHandler items(IItemHandler original, boolean input) {
        return new IItemHandler() {
            private boolean slot(int i) { return i == (input ? 0 : 1) && i < original.getSlots(); }
            public int getSlots() { return original.getSlots(); }
            public ItemStack getStackInSlot(int i) { return slot(i) ? original.getStackInSlot(i) : ItemStack.EMPTY; }
            public int getSlotLimit(int i) { return slot(i) ? original.getSlotLimit(i) : 0; }
            public boolean isItemValid(int i, ItemStack stack) { return input && slot(i) && original.isItemValid(i, stack); }
            public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
                return input && slot(i) ? original.insertItem(i, stack, simulate) : stack;
            }
            public ItemStack extractItem(int i, int amount, boolean simulate) {
                return !input && slot(i) ? original.extractItem(i, amount, simulate) : ItemStack.EMPTY;
            }
        };
    }

    /** Expose only the matching native tank so output filters never inspect intake. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            private int nativeTank() { return input ? 0 : 1; }
            private boolean available() { return original.getTanks() > nativeTank(); }
            public int getTanks() { return available() ? 1 : 0; }
            public FluidStack getFluidInTank(int tank) {
                return tank == 0 && available() ? original.getFluidInTank(nativeTank()) : FluidStack.EMPTY;
            }
            public int getTankCapacity(int tank) { return tank == 0 && available() ? original.getTankCapacity(nativeTank()) : 0; }
            public boolean isFluidValid(int tank, FluidStack stack) {
                return input && tank == 0 && available() && original.isFluidValid(nativeTank(), stack);
            }
            public int fill(FluidStack stack, FluidAction action) {
                return input && available() ? original.fill(stack, action) : 0;
            }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                if (input || !available() || stack.isEmpty()) return FluidStack.EMPTY;
                var output = original.getFluidInTank(1);
                if (output.isEmpty() || !FluidStack.isSameFluidSameComponents(output, stack)) return FluidStack.EMPTY;
                return original.drain(stack, action);
            }
            public FluidStack drain(int amount, FluidAction action) {
                if (input || !available() || amount <= 0) return FluidStack.EMPTY;
                var output = original.getFluidInTank(1);
                return output.isEmpty() ? FluidStack.EMPTY : original.drain(output.copyWithAmount(amount), action);
            }
        };
    }
}
