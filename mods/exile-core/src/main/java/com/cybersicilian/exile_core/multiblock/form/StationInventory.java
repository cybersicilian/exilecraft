package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Concatenate native addresses for a single operation without copying stock or
 * assuming the component inventories implement IItemHandlerModifiable. */
record StationInventory(List<IItemHandler> rows) implements IItemHandler {
    private record Slot(IItemHandler owner,int index) {}

    private Slot slot(int index) {
        if (index<0) return null;
        for (var row:rows) {
            if (index<row.getSlots()) return new Slot(row,index);
            index-=row.getSlots();
        }
        return null;
    }

    @Override public int getSlots() { return rows.stream().mapToInt(IItemHandler::getSlots).sum(); }
    @Override public ItemStack getStackInSlot(int index) {
        var s=slot(index);
        return s==null?ItemStack.EMPTY:s.owner.getStackInSlot(s.index).copy();
    }
    @Override public int getSlotLimit(int index) {
        var s=slot(index);
        return s==null?0:s.owner.getSlotLimit(s.index);
    }
    @Override public boolean isItemValid(int index,ItemStack stack) {
        var s=slot(index);
        return s!=null && s.owner.isItemValid(s.index,stack);
    }
    @Override public ItemStack insertItem(int index,ItemStack stack,boolean simulate) {
        var s=slot(index);
        return s==null?stack:s.owner.insertItem(s.index,stack,simulate);
    }
    @Override public ItemStack extractItem(int index,int count,boolean simulate) {
        var s=slot(index);
        return s==null || count<=0?ItemStack.EMPTY:s.owner.extractItem(s.index,count,simulate);
    }
}
