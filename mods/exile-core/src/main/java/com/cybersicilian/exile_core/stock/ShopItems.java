package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The machine shop's item faces ({@link FormedItemFaces}, as the lumber mill's): the rack takes bar stock from a funnel,
 * chute or belt by the hand's rules (ingots that press or roll, and plates and rods at the laser grade, one metal at a
 * time, up to the rack's capacity), and the bins give what is cut, a stack a slot. Each call reads the shop's stock
 * fresh, so a hand and a funnel never disagree.
 */
final class ShopItems {
    private ShopItems() {}

    static void register() {
        FormedItemFaces.register(MachineShop.INSTANCE, ShopItems::at);
    }

    @Nullable
    static IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part) {
        if (MachineShop.RACK.equals(part)) return new Rack(m, level);
        if (MachineShop.BINS.equals(part)) return new Bins(m, level);
        return null;
    }

    /** One slot that only takes, and shows nothing. */
    record Rack(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        @Override public int getSlots() { return 1; }

        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !isItemValid(slot, stack)) return stack;
            FormedStock s = MachineShop.stock(m);
            ItemStack left = stack.copy();
            if (simulate) s.load(left, MachineShop.rackCap(m));
            else MachineShop.load(m, level, s, left, MachineShop.laserGrade(m));
            return left;
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && Machining.machines(level, stack, MachineShop.laserGrade(m)) && MachineShop.stock(m).bedTakes(stack);
        }
    }

    /** The bins' stacks, one slot each, that only give. */
    record Bins(FormedMasterBlockEntity m, ServerLevel level) implements IItemHandler {
        @Override public int getSlots() { return MachineShop.BIN_SLOTS; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            List<ItemStack> t = MachineShop.stock(m).table();
            return slot >= 0 && slot < t.size() ? t.get(slot).copy() : ItemStack.EMPTY;
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;
            FormedStock s = MachineShop.stock(m);
            List<ItemStack> t = s.table();
            if (slot < 0 || slot >= t.size()) return ItemStack.EMPTY;
            ItemStack held = t.get(slot);
            ItemStack out = held.copyWithCount(Math.min(amount, held.getCount()));
            if (simulate) return out;
            held.shrink(out.getCount());
            if (held.isEmpty()) s.lift(slot);
            MachineShop.save(m, s);
            return out;
        }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    }
}
