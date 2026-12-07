package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The silo's item faces (#2597): the hatch takes grain from a hopper, chute or funnel above it, and the chute gives
 * grain to a funnel, hopper or belt at the base, by the same rules as a hand: one kind of grain, the store's capacity,
 * and the sealed batch day ({@link SiloStore}). Every other cell of the tower has no item face.
 *
 * <p>Formed cells are the form system's own block entities, shared by every formed machine, so the faces are
 * registered on them and answer only for a grain silo's hatch and chute cells; any other machine's cell gets null and
 * falls through to the next provider. Forming and unforming replace the blocks, which drops any cached face.
 */
public final class SiloItems {
    private SiloItems() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.PART_BE.get(),
                    (be, side) -> at(be.getLevel(), be.getBlockPos()));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.MASTER_BE.get(),
                    (be, side) -> at(be.getLevel(), be.getBlockPos()));
        }
    }

    /** The item face of a formed cell: the hatch's or the chute's for a grain silo, else null. */
    static IItemHandler at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return null;
        FormedMasterBlockEntity m = FormedParts.master(level, pos).orElse(null);
        if (m == null || FormBehaviours.of(m.definition()).orElse(null) != GrainSilo.INSTANCE) return null;
        BlockPos o = pos.subtract(m.controllerPos());
        String part = m.knownLayout().flatMap(l -> l.partAt(o.getX(), o.getY(), o.getZ()))
                .map(FormLayout.PartCell::part).orElse("");
        if (GrainSilo.HATCH.equals(part)) return new Face(m, server, true);
        if (GrainSilo.CHUTE.equals(part)) return new Face(m, server, false);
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
            if (!hatch || slot != 0 || stack.isEmpty()) return stack;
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
            if (hatch || slot != 0 || amount <= 0) return ItemStack.EMPTY;
            SiloStore store = store();
            return simulate ? store.take(amount, FoodStacks.today(level)) : GrainSilo.draw(m, level, store, amount, false);
        }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return hatch && store().takes(stack); }
    }
}
