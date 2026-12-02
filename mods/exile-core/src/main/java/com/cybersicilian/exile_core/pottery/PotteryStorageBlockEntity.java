package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodKeeping;
import com.cybersicilian.exile_core.food.FoodStamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A crock's or storage jar's contents (By hand tab: the first containers that slow spoilage). Items only: placeable
 * blocks belong in a stockpile (Design tab: Storage). Food ages slower inside: a stack going in is marked as stored
 * ({@link FoodKeeping}) at its room's rate times the container's ({@link Spoilage#rate(Spoilage.Storage,
 * Spoilage.Container)}), so food in a crock ages half as fast, and a crock in a cellar keeps twice as long again; a
 * stack coming out settles to a plain batch day. The room is read at a day's average sun; the keeping sweep re-marks
 * the contents when the room changes.
 */
public class PotteryStorageBlockEntity extends BlockEntity implements KeepsState, FoodKeeping.FoodKeeper {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("items"); }

    private final Spoilage.Container container;
    private final Handler items;

    public PotteryStorageBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.STORAGE_BE.get(), pos, state);
        PotteryStorageBlock block = state.getBlock() instanceof PotteryStorageBlock b ? b : null;
        container = block == null ? Spoilage.Container.STORAGE_JAR : block.container();
        items = new Handler(block == null ? 6 : block.slots());
    }

    public IItemHandler items() { return items; }

    public Handler handler() { return items; }

    @Override
    public double keepFactor() { return container.factor(); }

    private long today() { return level == null ? 0L : FoodStacks.today(level); }

    /** How fast food ages in here: the room's storage band times the container's factor; warm with no level. */
    public double rate() { return level == null ? container.factor() : FoodKeeping.rate(level, worldPosition, this); }

    public final class Handler extends ItemStackHandler {
        Handler(int slots) { super(slots); }

        @Override
        protected void onContentsChanged(int slot) { setChanged(); }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return PotteryStorageBlock.accepts(stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            ItemStack rest = super.insertItem(slot, stack, simulate);
            if (!simulate && level != null) FoodKeeping.keep(getStackInSlot(slot), today(), rate());
            return rest;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack out = super.extractItem(slot, amount, simulate);
            if (out.isEmpty()) return out;
            out = out.copy();
            FoodKeeping.settle(out, today());
            return out;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        // saves from before #84 kept the day each slot went in beside the items: carry it onto the stamps
        long[] stored = tag.getLongArray("stored_day");
        for (int i = 0; i < Math.min(stored.length, items.getSlots()); i++) {
            ItemStack stack = items.getStackInSlot(i);
            FoodStamp s = stack.get(ExileFood.STAMP.get());
            if (s != null && !s.stored() && !s.shelf().neverSpoils()) {
                stack.set(ExileFood.STAMP.get(), new FoodStamp(s.batchDay(), s.grade(), s.cookLevel(), s.freshDays(),
                        s.rotDays(), s.rots(), stored[i], (float) container.factor()));
            }
        }
    }
}
