package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Narrow views of the actual native sided capabilities; no machine state is owned here. */
final class CentrifugeBlockAccess {
    private CentrifugeBlockAccess() {}

    private static boolean matches(BlockEntity owner) {
        return owner != null && owner.getClass().getName().equals("rearth.oritech.block.entity.processing.CentrifugeBlockEntity")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:centrifuge_block");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!matches(owner) || face == null || role == null) return false;
        return switch (role) {
            case INPUT, OUTPUT, FLUID, DRAIN, RECEIVER, PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!matches(owner) || face == null) return null;
        return "Keep the rotor accessible; feed slot 1 and route the two product slots separately. Fluid feed and drain require the native fluid addon and a live sided capability.";
    }

    public static IItemHandler items(IItemHandler original, boolean input) {
        if (original == null) return null;
        return new IItemHandler() {
            private boolean valid(int slot) { return original.getSlots() == 3 && slot >= 0 && slot < 3 && (input ? slot == 0 : slot > 0); }
            public int getSlots() { return original.getSlots() == 3 ? 3 : 0; }
            public ItemStack getStackInSlot(int slot) { return valid(slot) ? original.getStackInSlot(slot).copy() : ItemStack.EMPTY; }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return input && valid(slot) ? original.insertItem(slot, stack, simulate) : stack;
            }
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return !input && valid(slot) && amount > 0 ? original.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
            public int getSlotLimit(int slot) { return valid(slot) ? original.getSlotLimit(slot) : 0; }
            public boolean isItemValid(int slot, ItemStack stack) { return input && valid(slot) && original.isItemValid(slot, stack); }
        };
    }

    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        if (original == null) return null;
        return new IFluidHandler() {
            private boolean valid(int tank) { return original.getTanks() == 2 && tank == (input ? 0 : 1); }
            public int getTanks() { return original.getTanks() == 2 ? 2 : 0; }
            public FluidStack getFluidInTank(int tank) { return valid(tank) ? original.getFluidInTank(tank).copy() : FluidStack.EMPTY; }
            public int getTankCapacity(int tank) { return valid(tank) ? original.getTankCapacity(tank) : 0; }
            public boolean isFluidValid(int tank, FluidStack stack) { return input && valid(tank) && original.isFluidValid(tank, stack); }
            public int fill(FluidStack resource, FluidAction action) { return input && original.getTanks() == 2 ? original.fill(resource, action) : 0; }
            public FluidStack drain(FluidStack resource, FluidAction action) { return !input && original.getTanks() == 2 ? original.drain(resource, action) : FluidStack.EMPTY; }
            public FluidStack drain(int amount, FluidAction action) { if (input || original.getTanks() != 2 || amount <= 0) return FluidStack.EMPTY;
                var product = original.getFluidInTank(1);
                return product.isEmpty() ? FluidStack.EMPTY : original.drain(product.copyWithAmount(amount), action); }
        };
    }
}
