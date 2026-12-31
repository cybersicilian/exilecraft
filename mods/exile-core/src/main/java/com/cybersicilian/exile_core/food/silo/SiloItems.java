package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The silo's item faces (#2597): the hatch takes grain from a hopper, chute or funnel above it, and the chute gives
 * grain to a funnel, hopper or belt at the base, by the same rules as a hand: one kind of grain, the store's capacity,
 * and the sealed batch day ({@link SiloStore}). Every other cell of the tower has no item face.
 *
 * <p>The faces go through the shared provider for formed cells ({@link FormedItemFaces}, #2600), which finds the
 * cell's machine and part; any other machine's cell is not the silo's to answer.
 */
public final class SiloItems {
    private SiloItems() {}

    /** Gives the silo its faces through the shared provider ({@link FormedItemFaces}); called at common setup. */
    static void register() {
        FormedItemFaces.register(GrainSilo.INSTANCE, SiloItems::at);
    }

    /** The item face of a grain silo's cell: the hatch's or the chute's, else null. */
    @Nullable
    static IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part) {
        if (GrainSilo.HATCH.equals(part)) return new Face(m, level, true);
        if (GrainSilo.CHUTE.equals(part)) return new Face(m, level, false);
        return null;
    }

    /**
     * One slot over the silo's store, read fresh on every call (the machine's data is the one truth, so a hand and a
     * hopper never disagree). The hatch only takes and shows nothing; the chute only gives and shows up to a stack.
     */
    record Face(FormedMasterBlockEntity m, ServerLevel level, boolean hatch) implements IItemHandler {
        private SiloStore store() { return SiloStore.read(m.data(), level.registryAccess()); }

        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (hatch || slot != 0) return ItemStack.EMPTY;
            return store().take(Integer.MAX_VALUE, FoodStacks.today(level));   // a look: the read store is not saved
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!hatch || slot != 0 || stack.isEmpty() || !MachineSettings.running(m)) return stack;
            SiloStore store = store();
            ItemStack left = stack.copy();
            if (simulate) {
                store.pour(left, GrainSilo.capacity(m), FoodStacks.today(level));
                return left;
            }
            GrainSilo.pour(m, level, store, left, false);
            return left;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (hatch || slot != 0 || amount <= 0 || !MachineSettings.running(m)) return ItemStack.EMPTY;
            SiloStore store = store();
            return simulate ? store.take(amount, FoodStacks.today(level)) : GrainSilo.draw(m, level, store, amount, false);
        }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return hatch && store().takes(stack); }
    }
}
