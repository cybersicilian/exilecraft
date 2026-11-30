package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.keep.KeepsState;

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
 * is buried travels on the item when it is broken (KeepsState), so breaking a full landfill never empties it.
 */
public final class LandfillBlockEntity extends BlockEntity implements KeepsState {
    private int garbage;
    private int tailings;
    private final IItemHandler handler = new Hopper();

    public LandfillBlockEntity(BlockPos pos, BlockState state) { super(GarbageRegistry.LANDFILL_BE.get(), pos, state); }

    public int garbage() { return garbage; }

    public int tailings() { return tailings; }

    public int fill() { return garbage + tailings; }

    /** 0 when the data gives this block no sink row. */
    public int capacity() {
        GarbageTable.Sink s = GarbageTable.INSTANCE.sinkFor(getBlockState().getBlock());
        return s == null ? 0 : s.capacity();
    }

    public IItemHandler handler() { return handler; }

    /** Buries what fits of {@code stack} (garbage items; tailings only if lined); returns what is left. */
    public ItemStack insert(ItemStack stack, boolean simulate) {
        GarbageTable.Sink sink = GarbageTable.INSTANCE.sinkFor(getBlockState().getBlock());
        if (sink == null || stack.isEmpty()) return stack;
        boolean isTailings = stack.is(GarbageRegistry.TAILINGS_ITEMS);
        if (!isTailings && !stack.is(GarbageRegistry.GARBAGE_ITEMS)) return stack;
        if (!Landfill.takes(sink.lined(), isTailings)) return stack;
        int n = Landfill.accept(fill(), sink.capacity(), stack.getCount());
        if (n <= 0) return stack;
        if (!simulate) {
            if (isTailings) tailings += n; else garbage += n;
            setChanged();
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        garbage = tag.getInt("garbage");
        tailings = tag.getInt("tailings");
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
