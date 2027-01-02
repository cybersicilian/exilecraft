package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;

/** Narrow the native assembler's sided capabilities; never manufacture a capability. */
final class AssemblerBlockAccess {
    private AssemblerBlockAccess() {}

    private static boolean assembler(BlockEntity owner) {
        return owner != null
                && owner.getClass().getName().equals("rearth.oritech.block.entity.processing.AssemblerBlockEntity")
                && "oritech:assembler_block".equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString());
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!assembler(owner) || face == null || role == null) return false;
        var level=owner.getLevel();
        var at=owner.getBlockPos();
        if (owner.isRemoved() || level==null || !level.hasChunkAt(at) || level.getBlockEntity(at)!=owner) return false;
        return switch (role) {
            case INPUT, OUTPUT -> {
                var items=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,at,face);
                yield items!=null && items.getSlots()==5;
            }
            case RECEIVER -> {
                var power=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,at,face);
                yield power!=null && power.canReceive();
            }
            case PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!assembler(owner) || face == null) return "Assembler side unavailable.";
        return "Assembler: supply components to input slots 0–3 and collect slot 4; "
                + "in native sided mode the top only accepts input, the bottom only exports, "
                + "and each horizontal side selects one input slot. Pair opposing Auxiliary Chambers, then sneak-use both hatches to expose a second independently powered cell.";
    }

    /** Keep native slot numbers and forward once to the actual sided handler. */
    public static IItemHandler items(IItemHandler original, boolean input) {
        return new IItemHandler() {
            private boolean slot(int i) { return i >= 0 && i < original.getSlots(); }
            private boolean feed(int i) { return input && slot(i) && i < 4; }
            private boolean take(int i) { return !input && slot(i) && i == 4; }
            public int getSlots() { return original.getSlots(); }
            public ItemStack getStackInSlot(int i) {
                return (feed(i) || take(i)) ? original.getStackInSlot(i).copy() : ItemStack.EMPTY;
            }
            public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
                return isItemValid(i, stack) ? original.insertItem(i, stack, simulate) : stack;
            }
            public ItemStack extractItem(int i, int amount, boolean simulate) {
                return take(i) ? original.extractItem(i, amount, simulate) : ItemStack.EMPTY;
            }
            public int getSlotLimit(int i) { return (feed(i) || take(i)) ? original.getSlotLimit(i) : 0; }
            public boolean isItemValid(int i, ItemStack stack) {
                return feed(i) && original.isItemValid(i, stack);
            }
        };
    }
}
