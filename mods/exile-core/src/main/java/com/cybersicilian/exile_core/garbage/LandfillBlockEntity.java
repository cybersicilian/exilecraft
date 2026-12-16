package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;

import com.cybersicilian.exile.rules.world.Landfill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What is buried in one landfill: garbage and tailings counted in items, against the capacity its sink row sets. What
 * is buried travels on the item when it is broken (KeepsState), so breaking a full landfill never empties it. A sink
 * row that unmakes (the Nullium bin, #1077) buries nothing: it only counts what it has unmade, and never fills.
 */
public final class LandfillBlockEntity extends BlockEntity implements KeepsState, Moves {
    /** The heap in the pit, as high as the pit is full. */
    public static final int FILL = 0;
    private final PartState parts = new PartState(1);
    private int garbage;
    private int tailings;
    /** Items an unmaking sink has destroyed, for the record (they take no room). */
    private long unmade;
    private final IItemHandler handler = new Hopper();

    public LandfillBlockEntity(BlockPos pos, BlockState state) { super(GarbageRegistry.LANDFILL_BE.get(), pos, state); }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        heaped();   // the sink table may have loaded after the block did
        parts.write(tag);
        return tag;
    }

    private void heaped() { parts.set(this, FILL, fill() == 0 ? 0 : (float) Math.max(0.05, fraction())); }

    public int garbage() { return garbage; }

    public int tailings() { return tailings; }

    public int fill() { return garbage + tailings; }

    public long unmade() { return unmade; }

    /** Whether this block's sink row unmakes what it takes (never fills). */
    public boolean unmakes() {
        GarbageTable.Sink s = GarbageTable.INSTANCE.sinkFor(getBlockState().getBlock());
        return s != null && s.unmakes();
    }

    /** How full it reads, 0 to 1: an unmaking sink always reads empty; a sink with no row reads full. */
    public double fraction() {
        if (unmakes()) return 0;
        int capacity = capacity();
        return capacity <= 0 ? 1 : fill() / (double) capacity;
    }

    /** 0 when the data gives this block no sink row. */
    public int capacity() {
        GarbageTable.Sink s = GarbageTable.INSTANCE.sinkFor(getBlockState().getBlock());
        return s == null ? 0 : s.capacity();
    }

    public IItemHandler handler() { return handler; }

    /** Buries (or unmakes) what fits of {@code stack} (garbage items; tailings only if lined); returns what is left. */
    public ItemStack insert(ItemStack stack, boolean simulate) {
        GarbageTable.Sink sink = GarbageTable.INSTANCE.sinkFor(getBlockState().getBlock());
        if (sink == null || stack.isEmpty()) return stack;
        boolean isTailings = stack.is(GarbageRegistry.TAILINGS_ITEMS);
        if (!isTailings && !stack.is(GarbageRegistry.GARBAGE_ITEMS)) return stack;
        if (!Landfill.takes(sink.lined(), isTailings)) return stack;
        int n = Landfill.accept(fill(), sink.capacity(), stack.getCount(), sink.unmakes());
        if (n <= 0) return stack;
        if (!simulate) {
            if (sink.unmakes()) unmade += n;
            else if (isTailings) tailings += n;
            else garbage += n;
            setChanged();
            heaped();
        }
        ItemStack rest = stack.copy();
        rest.shrink(n);
        return rest;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("garbage", garbage);
        tag.putInt("tailings", tailings);
        if (unmade > 0) tag.putLong("unmade", unmade);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        garbage = tag.getInt("garbage");
        tailings = tag.getInt("tailings");
        unmade = tag.getLong("unmade");
        if (tag.contains("parts")) parts.read(tag);   // a client's copy
    }

    /** Hoppers and pipes may put garbage in; nothing comes out (it is buried). */
    private final class Hopper implements IItemHandler {
        @Override public int getSlots() { return 1; }

        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return insert(stack, simulate); }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return insert(stack, true).getCount() < stack.getCount(); }
    }
}
