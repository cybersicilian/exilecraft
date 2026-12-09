package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The lumber mill's item faces ({@link FormedItemFaces}, as the stoneworks yard's): the deck takes logs from a funnel,
 * chute or belt by the hand's rules (logs that saw, one species at a time, up to the deck's capacity), and the tables
 * give what is cut, a stack a slot. Each call reads the mill's stock fresh, so a hand and a funnel never disagree.
 */
final class MillItems {
    private MillItems() {}

    static void register() {
        FormedItemFaces.register(LumberMill.INSTANCE, MillItems::at);
    }

    @Nullable
    static IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part) {
        if (LumberMill.DECK.equals(part)) return new Deck(m, level);
        if (LumberMill.TABLES.equals(part)) return new Tables(m, level);
        return null;
    }

    /** One slot that only takes, and shows nothing. */
    record Deck(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        @Override public int getSlots() { return 1; }

        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !isItemValid(slot, stack)) return stack;
            FormedStock s = LumberMill.stock(m);
            ItemStack left = stack.copy();
            if (simulate) s.load(left, LumberMill.deckCap(m));
            else LumberMill.load(m, level, s, left);
            return left;
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && Sawing.saws(level, stack) && LumberMill.stock(m).bedTakes(stack);
        }
    }

    /** The tables' stacks, one slot each, that only give. */
    record Tables(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        @Override public int getSlots() { return LumberMill.TABLE_SLOTS; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            List<ItemStack> t = LumberMill.stock(m).table();
            return slot >= 0 && slot < t.size() ? t.get(slot).copy() : ItemStack.EMPTY;
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;
            FormedStock s = LumberMill.stock(m);
            List<ItemStack> t = s.table();
            if (slot < 0 || slot >= t.size()) return ItemStack.EMPTY;
            ItemStack held = t.get(slot);
            ItemStack out = held.copyWithCount(Math.min(amount, held.getCount()));
            if (simulate) return out;
            held.shrink(out.getCount());
            if (held.isEmpty()) s.lift(slot);
            LumberMill.save(m, s);
            return out;
        }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    }
}
