package com.cybersicilian.exile_core.holder;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * A holder lying in a container slot (your own inventory, a chest), seen as storage of its own (#2686): what crafting
 * from nearby storage, the nearby panel and town stock read and take from, so a seed recipe at a station draws its
 * seeds out of a packet. Each line the holder had when this view was made is one slot, its whole count in it; taking
 * from a slot takes from that line, every item exactly as it went in. Nothing goes in this way: a holder fills by
 * folding, pickup and clicks. Every change writes a new holder back into the host slot (an emptied holder is gone), so
 * the container saves and syncs as for any other edit. The parts pouch's {@code PouchHandler} works the same way.
 */
public final class HolderStore implements IItemHandler {
    private final IItemHandlerModifiable host;
    private final int slot;
    private final List<ItemStack> lines;

    private HolderStore(IItemHandlerModifiable host, int slot) {
        this.host = host;
        this.slot = slot;
        List<ItemStack> items = new ArrayList<>();
        for (HolderLines.Line l : HolderItem.lines(host.getStackInSlot(slot)).lines()) items.add(l.item());
        this.lines = items;
    }

    /** A storage view of each holder lying in {@code host}; empty when there are none or its slots can't be set. */
    public static List<IItemHandler> inside(IItemHandler host) {
        if (!(host instanceof IItemHandlerModifiable m)) return List.of();
        List<IItemHandler> out = null;
        for (int i = 0; i < m.getSlots(); i++) {
            ItemStack s = m.getStackInSlot(i);
            if (!HolderItem.is(s) || HolderItem.lines(s).isEmpty()) continue;
            if (out == null) out = new ArrayList<>();
            out.add(new HolderStore(m, i));
        }
        return out == null ? List.of() : out;
    }

    private ItemStack holder() {
        return host.getStackInSlot(slot);
    }

    /** The line now holding things like {@code item}, or -1 (a hand or hopper may have moved the holder since). */
    private int lineOf(ItemStack item) {
        ItemStack h = holder();
        if (!HolderItem.is(h)) return -1;
        List<HolderLines.Line> now = HolderItem.lines(h).lines();
        for (int i = 0; i < now.size(); i++) if (now.get(i).matches(item)) return i;
        return -1;
    }

    @Override
    public int getSlots() {
        return lines.size();
    }

    @Override
    public ItemStack getStackInSlot(int i) {
        if (i < 0 || i >= lines.size()) return ItemStack.EMPTY;
        int at = lineOf(lines.get(i));
        return at < 0 ? ItemStack.EMPTY : lines.get(i).copyWithCount(HolderItem.lines(holder()).lines().get(at).count());
    }

    @Override
    public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override
    public ItemStack extractItem(int i, int amount, boolean simulate) {
        if (amount <= 0 || i < 0 || i >= lines.size()) return ItemStack.EMPTY;
        int at = lineOf(lines.get(i));
        if (at < 0) return ItemStack.EMPTY;
        ItemStack h = holder();
        HolderLines now = HolderItem.lines(h);
        int n = Math.min(amount, Math.min(now.lines().get(at).count(), lines.get(i).getMaxStackSize()));
        if (n <= 0) return ItemStack.EMPTY;
        if (simulate) return lines.get(i).copyWithCount(n);
        HolderLines.Mutable m = new HolderLines.Mutable(now, s -> now.capacity());   // taking never changes the capacity
        ItemStack out = m.take(at, n);
        ItemStack next = h.copy();
        if (m.isEmpty()) next = ItemStack.EMPTY;
        else next.set(Holders.LINES.get(), m.toImmutable());
        host.setStackInSlot(slot, next);
        return out;
    }

    @Override
    public int getSlotLimit(int i) {
        return i < 0 || i >= lines.size() ? 0 : HolderItem.lines(holder()).capacity();
    }

    @Override
    public boolean isItemValid(int i, ItemStack stack) {
        return false;
    }
}
