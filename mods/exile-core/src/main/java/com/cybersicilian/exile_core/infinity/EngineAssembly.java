package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/** The assembly face accepts only the outstanding quantities. Never accept an extra stack into a full ring. */
record EngineAssembly(FormedMachine machine) implements IItemHandler {
    private record Stock(EnginePart part, int amount) {}
    private static final List<Stock> BILL = List.of(
            new Stock(EnginePart.REINFORCED_STARSTEEL_GIRDER, 32),
            new Stock(EnginePart.GRAVITATIONAL_BEARING, 8),
            new Stock(EnginePart.PRISMIUM_FIELD_COIL, 8),
            new Stock(EnginePart.CRYOGENIC_CONDUIT, 16),
            new Stock(EnginePart.RESONANCE_CAPACITOR, 12),
            new Stock(EnginePart.QUANTUM_REGULATOR, 4),
            new Stock(EnginePart.CONTAINMENT_LENS, 6));

    private int installed(Stock stock) {
        return Math.clamp(machine.data().getInt(stock.part().id.getPath()), 0, stock.amount());
    }

    EnginePart missing() {
        for (var part : BILL) if (installed(part) < part.amount()) return part.part();
        return null;
    }

    @Override public int getSlots() { return BILL.size(); }
    @Override public int getSlotLimit(int slot) { return BILL.get(slot).amount(); }
    @Override public ItemStack getStackInSlot(int slot) {
        var stock = BILL.get(slot);
        return stock.part().stack().copyWithCount(installed(stock));
    }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty()
                && stack.is(BILL.get(slot).part().stack().getItem());
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        var stock = BILL.get(slot);
        int present = installed(stock);
        int take = Math.min(stock.amount() - present, stack.getCount());
        if (take <= 0) return stack;
        if (!simulate) {
            machine.data().putInt(stock.part().id.getPath(), present + take);
            machine.changed();
        }
        return stack.copyWithCount(stack.getCount() - take);
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

    void release() {
        for (var stock : BILL) {
            int count = installed(stock);
            machine.data().remove(stock.part().id.getPath());
            if (count > 0) Block.popResource(machine.level(), machine.controllerPos().above(),
                    stock.part().stack().copyWithCount(count));
        }
    }
}
