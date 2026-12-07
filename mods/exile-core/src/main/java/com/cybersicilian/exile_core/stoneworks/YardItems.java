package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The stoneworks yard's item faces (#2600, {@link FormedItemFaces}): the crusher bed takes rubble from a funnel, chute
 * or hopper by the hand's rules (stone the yard can dress in the form set, one kind at a time, up to the bed's
 * capacity), and the mason tables give their dressed stone to a funnel, hopper or belt, a stack a slot. The saw and the
 * frame have no item face. Each call reads the yard's store fresh, so a hand and a funnel never disagree.
 */
final class YardItems {
    private YardItems() {}

    static void register() {
        FormedItemFaces.register(StoneYard.INSTANCE, YardItems::at);
    }

    @Nullable
    static IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part) {
        if (StoneYard.BED.equals(part)) return new Bed(m, level);
        if (StoneYard.TABLES.equals(part)) return new Tables(m, level);
        return null;
    }

    /** One slot that only takes, and shows nothing. */
    record Bed(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        @Override public int getSlots() { return 1; }

        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !isItemValid(slot, stack)) return stack;
            YardStore y = YardStore.read(m.data(), level.registryAccess());
            ItemStack left = stack.copy();
            if (simulate) y.load(left, StoneYard.bedCap(m));
            else StoneYard.load(m, level, y, left);
            return left;
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && !StoneDressing.product(level, StoneYard.ID, stack, YardPanel.form(m)).isEmpty()
                    && YardStore.read(m.data(), level.registryAccess()).bedTakes(stack);
        }
    }

    /** The tables' stacks, one slot each, that only give. */
    record Tables(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        private YardStore store() { return YardStore.read(m.data(), level.registryAccess()); }

        @Override public int getSlots() { return YardStore.TABLE_SLOTS; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            List<ItemStack> t = store().tables();
            return slot >= 0 && slot < t.size() ? t.get(slot).copy() : ItemStack.EMPTY;
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;
            YardStore y = store();
            List<ItemStack> t = y.tables();
            if (slot < 0 || slot >= t.size()) return ItemStack.EMPTY;
            ItemStack s = t.get(slot);
            ItemStack out = s.copyWithCount(Math.min(amount, s.getCount()));
            if (simulate) return out;
            s.shrink(out.getCount());
            if (s.isEmpty()) y.lift(slot);
            StoneYard.save(m, level, y);
            return out;
        }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    }
}
