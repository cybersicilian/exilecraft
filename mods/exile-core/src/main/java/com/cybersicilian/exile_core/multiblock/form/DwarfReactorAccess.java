package com.cybersicilian.exile_core.multiblock.form;

import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Narrow the reactor's native sided capabilities; never replace their storage or locks. */
final class DwarfReactorAccess {
    private DwarfReactorAccess() {}

    private static boolean owner(BlockEntity owner) {
        return owner != null && owner.getClass().getName().equals("com.crist.celestech.generador.GeneradorBE")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("celestech:dwarf_reactor");
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || role == null || owner.isRemoved() || owner.getLevel() == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        if (role == FrameSocket.Role.INPUT || role == FrameSocket.Role.OUTPUT) {
            var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
            return handler != null && handler.getSlots() > 0 && (role != FrameSocket.Role.OUTPUT || astroComponent() != null);
        }
        if (role == FrameSocket.Role.GENERATOR) {
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
            return energy != null && energy.canExtract();
        }
        return false;
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner) || face == null) return null;
        return "Dwarf reactor: use separate item input, spent-cell output and power export fittings on native available sides. "
                + "The output accepts only a cell without an astro component; native extraction locks still apply. "
                + "Other reactor families' matter inputs and byproducts are not exposed.";
    }

    private static DataComponentType<?> astroComponent() {
        try {
            var field = Class.forName("com.crist.celestech.registro.ModComponentes").getField("ASTRO");
            Object value = field.get(null);
            if (value instanceof Supplier<?> supplier && supplier.get() instanceof DataComponentType<?> type) return type;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Optional mod or changed API: no spent-cell extraction without proof.
        }
        return null;
    }

    /** Slot 0 is the cell. Preserve the native handler's own validity and extraction rules. */
    public static IItemHandler items(IItemHandler original, boolean input) {
        return new IItemHandler() {
            private boolean cell(int slot) { return slot == 0 && slot < original.getSlots(); }
            public int getSlots() { return original.getSlots(); }
            public ItemStack getStackInSlot(int slot) { return cell(slot) ? original.getStackInSlot(slot).copy() : ItemStack.EMPTY; }
            public int getSlotLimit(int slot) { return cell(slot) ? original.getSlotLimit(slot) : 0; }
            public boolean isItemValid(int slot, ItemStack stack) { return input && cell(slot) && original.isItemValid(slot, stack); }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return input && cell(slot) ? original.insertItem(slot, stack, simulate) : stack;
            }
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (input || !cell(slot) || amount <= 0) return ItemStack.EMPTY;
                var component = astroComponent();
                var stack = original.getStackInSlot(slot);
                if (component == null || stack.isEmpty() || stack.has(component) || !original.isItemValid(slot, stack)) return ItemStack.EMPTY;
                return original.extractItem(slot, amount, simulate);
            }
        };
    }
}
