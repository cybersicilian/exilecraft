package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile.rules.infinity.SupplyPlan.Service;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/** Each service contact has its own inlet. Production cannot empty a running engine's reserve.
 * A partially spent unit remains in the machine across restarts and shared demands. */
record ServiceMedia(FormedMachine machine, Service service) implements IItemHandler {
    private static final String STOCK = "serviceStock";
    private static final String REMAINING = "serviceRemaining";
    private static final int UNITS = 20;

    static ServiceMedia of(FormedMachine machine) {
        for (var service : Service.values())
            if (service.machine.equals(machine.definition().getPath())) return new ServiceMedia(machine, service);
        throw new IllegalArgumentException("Unknown service " + machine.definition());
    }

    private ItemStack material() {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(service.medium)));
    }

    private int count() { return Math.clamp(machine.data().getInt(STOCK), 0, getSlotLimit(0)); }
    private int remaining() { return Math.clamp(machine.data().getInt(REMAINING), 0, UNITS - 1); }

    boolean canSupply(int demand) { return remaining() + count() * UNITS >= demand; }

    void consume(int demand) {
        int units = remaining() - demand;
        if (units < 0) {
            machine.data().putInt(STOCK, count() - 1);
            units += UNITS;
        }
        machine.data().putInt(REMAINING, units);
        machine.changed();
    }

    @Override public int getSlots() { return 1; }
    @Override public int getSlotLimit(int slot) { return material().getMaxStackSize(); }
    @Override public ItemStack getStackInSlot(int slot) { return material().copyWithCount(count()); }

    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && stack.is(material().getItem());
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        int moved = Math.min(stack.getCount(), getSlotLimit(slot) - count());
        if (moved > 0 && !simulate) {
            machine.data().putInt(STOCK, count() + moved);
            machine.changed();
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

    void release() {
        var stock = getStackInSlot(0);
        machine.data().remove(STOCK);
        machine.data().remove(REMAINING);
        if (!stock.isEmpty()) Block.popResource(machine.level(), machine.controllerPos().above(), stock);
    }

    ItemStack required() { return material(); }
    int units() { return count() * UNITS + remaining(); }
}
