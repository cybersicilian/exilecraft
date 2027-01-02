package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;

/** Native deep-drill spoil access; the caller owns the live sided capability and frame checks. */
final class DeepDrillBlockAccess {
    private DeepDrillBlockAccess() {}

    private static boolean owner(BlockEntity owner) {
        return owner != null && !owner.isRemoved()
                && owner.getClass().getName().equals("rearth.oritech.block.entity.interaction.DeepDrillEntity")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:deep_drill_block");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || !face.getAxis().isHorizontal() || role != FrameSocket.Role.OUTPUT
                || owner.getLevel()==null) return false;
        var handler=owner.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                owner.getBlockPos(),face);
        return handler!=null && handler.getSlots()==1;
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner) || face == null) return null;
        return "Route spoil from a horizontal output; keep the shaft and node area clear. "
                + "The native drill exposes no replaceable drill-head service slot. Use the controller for assembly and node scanning.";
    }

    /** Narrow the actual sided handler to its sole product slot; never insert into it. */
    public static IItemHandler items(IItemHandler original, boolean input) {
        if (original == null || input) return null;
        return new IItemHandler() {
            private boolean slot(int slot) { return slot == 0 && original.getSlots() == 1; }
            public int getSlots() { return original.getSlots() == 1 ? 1 : 0; }
            public ItemStack getStackInSlot(int slot) { return slot(slot) ? original.getStackInSlot(slot).copy() : ItemStack.EMPTY; }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot(slot) && amount > 0 ? original.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
            public int getSlotLimit(int slot) { return slot(slot) ? original.getSlotLimit(slot) : 0; }
            public boolean isItemValid(int slot, ItemStack stack) { return false; }
        };
    }
}
