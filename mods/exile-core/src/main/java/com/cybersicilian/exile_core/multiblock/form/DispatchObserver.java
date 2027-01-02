package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** One native extraction. Only an actual delivery through the armed face moves the recovery head. */
record DispatchObserver(NativeAccess link,IItemHandler delegate) implements IItemHandler {
    static IItemHandler wrap(NativeAccess link,IItemHandler delegate) {
        if (delegate==null || link.role()!=FrameSocket.Role.OUTPUT
                || DockInterlock.bank(link.design().drawing().block())!=DockInterlock.SORT
                || !link.part().rack().guarded(link.face())) return delegate;
        return new DispatchObserver(link,delegate);
    }

    @Override public int getSlots() { return delegate.getSlots(); }
    @Override public ItemStack getStackInSlot(int i) { return delegate.getStackInSlot(i); }
    @Override public int getSlotLimit(int i) { return delegate.getSlotLimit(i); }
    @Override public boolean isItemValid(int i,ItemStack stack) { return false; }
    @Override public ItemStack insertItem(int i,ItemStack stack,boolean simulate) { return stack; }

    @Override public ItemStack extractItem(int slot,int count,boolean simulate) {
        var level=link.level();
        Row<FrameTool> selected=RackGrid.firstService(level,link.root(),DockInterlock.SORT);
        if (selected==null) return ItemStack.EMPTY;
        var address=selected.face();
        var pos=RackGrid.pos(address.at());
        var side=RackGrid.side(address);
        if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                || !part.fitted() || part.rack().module(side)!=selected.tool().value()) return ItemStack.EMPTY;
        long revision=part.rack().revision(side);
        var delivery=delegate.extractItem(slot,count,simulate);
        if (simulate || delivery.isEmpty()) return delivery;
        if (!part.isRemoved() && level.hasChunkAt(pos) && level.getBlockEntity(pos)==part
                && part.fitted() && part.rack().revision(side)==revision && part.rack().module(side)==selected.tool().value()) {
            part.rack().stroke(side,level.getGameTime(),delivery.getCount());
            level.blockEvent(pos,part.getBlockState().getBlock(),FaceRack.MOVE,side.get3DDataValue());
        }
        return delivery;
    }
}
