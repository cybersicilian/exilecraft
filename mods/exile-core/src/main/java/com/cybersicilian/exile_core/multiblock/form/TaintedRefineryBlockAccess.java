package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Direction-limited views of the controller's native sided capabilities. */
final class TaintedRefineryBlockAccess {
    private TaintedRefineryBlockAccess() {}

    private static boolean owner(BlockEntity owner) {
        return owner != null && !owner.isRemoved() && owner.getLevel() != null
                && owner.getClass().getName().equals("rearth.oritech.block.entity.processing.TaintedRefineryBlockEntity")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:tainted_refinery_block");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT, OUTPUT -> {
                var items=level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
                yield items!=null && items.getSlots()==2;
            }
            case FLUID, DRAIN -> {
                var tanks=level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
                yield tanks!=null && tanks.getTanks()==2;
            }
            case RECEIVER -> level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face) != null;
            case PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner) || face == null) return null;
        var handler = owner.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, owner.getBlockPos(), face);
        String selection = selectedFraction(owner);
        if (handler == null || handler.getTanks() != 2) {
            return "Tainted refinery service: " + selection
                    + "; tank layout unavailable. Check the native panel and isolate lines before service; native connections remain active.";
        }
        FluidStack feed = handler.getFluidInTank(0);
        FluidStack product = handler.getFluidInTank(1);
        return "Tainted refinery service: " + selection + "; feed " + tank(feed, handler.getTankCapacity(0))
                + "; product " + tank(product, handler.getTankCapacity(1))
                + (product.isEmpty() ? ". Product tank empty; verify the selected fraction in the native panel before starting."
                   : ". Residual product may block a different fraction: isolate lines and drain it using the native output before switching.")
                + " Recipe compatibility and external pipe contents unknown; native connections remain active.";
    }

    /** Public native field only. A missing or unexpected value is unknown, never guessed. */
    private static String selectedFraction(BlockEntity owner) {
        try {
            int selected = owner.getClass().getField("selectedOutput").getInt(owner);
            return selected >= 0 && selected <= 2 ? "selected fraction " + (selected + 1) + " of 3"
                    : "selected fraction unknown (invalid native value)";
        } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException e) {
            return "selected fraction unavailable";
        }
    }

    /** Identity and quantity are observations, not a claim about recipe compatibility. */
    private static String tank(FluidStack stack, int capacity) {
        if (stack.isEmpty()) return "empty (capacity " + capacity + ")";
        return BuiltInRegistries.FLUID.getKey(stack.getFluid()) + " " + stack.getAmount() + "/" + capacity
                + " mB (fluid components may differ)";
    }

    /** The pinned unsided layout is feed 0 and product 1. A remapped view is rejected. */
    public static IItemHandler items(IItemHandler original, boolean input) {
        return new IItemHandler() {
            private boolean valid(int slot) { return original != null && original.getSlots() == 2 && slot == (input ? 0 : 1); }
            public int getSlots() { return original != null && original.getSlots() == 2 ? 2 : 0; }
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

    /** Native fill targets tank 0 and native drain targets tank 1. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            private boolean valid(int tank) { return original != null && original.getTanks() == 2 && tank == (input ? 0 : 1); }
            public int getTanks() { return original != null && original.getTanks() == 2 ? 2 : 0; }
            public FluidStack getFluidInTank(int tank) { return valid(tank) ? original.getFluidInTank(tank).copy() : FluidStack.EMPTY; }
            public int getTankCapacity(int tank) { return valid(tank) ? original.getTankCapacity(tank) : 0; }
            public boolean isFluidValid(int tank, FluidStack stack) { return input && valid(tank) && original.isFluidValid(tank, stack); }
            public int fill(FluidStack stack, FluidAction action) {
                return input && valid(0) ? original.fill(stack, action) : 0;
            }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                if (input || !valid(1) || stack.isEmpty()) return FluidStack.EMPTY;
                var product = original.getFluidInTank(1);
                if (product.isEmpty() || !FluidStack.isSameFluidSameComponents(product, stack)) return FluidStack.EMPTY;
                return original.drain(stack.copyWithAmount(Math.min(stack.getAmount(), product.getAmount())), action);
            }
            public FluidStack drain(int amount, FluidAction action) {
                if (input || !valid(1) || amount <= 0) return FluidStack.EMPTY;
                var product = original.getFluidInTank(1);
                return product.isEmpty() ? FluidStack.EMPTY : original.drain(product.copyWithAmount(Math.min(amount, product.getAmount())), action);
            }
        };
    }
}
