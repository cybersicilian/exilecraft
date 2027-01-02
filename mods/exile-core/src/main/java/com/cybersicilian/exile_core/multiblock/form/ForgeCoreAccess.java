package com.cybersicilian.exile_core.multiblock.form;

import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Views over the pinned forge's native two-slot sided item handler. */
final class ForgeCoreAccess {
    private ForgeCoreAccess() {}
    private static final int CORE = 0, CELL = 1;

    private static boolean owner(BlockEntity owner, Direction face) {
        if (owner == null || face == null || owner.isRemoved() || owner.getLevel() == null
                || !owner.getLevel().hasChunkAt(owner.getBlockPos())
                || owner.getLevel().getBlockEntity(owner.getBlockPos()) != owner) return false;
        return owner.getClass().getName().equals("com.crist.celestech.forja.ForjaBE")
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString()
                        .equals("celestech:forge_core");
    }

    private static Object registered(String owner, String field) {
        try {
            Object value = Class.forName(owner).getField(field).get(null);
            return value instanceof Supplier<?> supplier ? supplier.get() : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }
    // Resolve the optional registry only after this tried-and-registered owner is present.
    private static final class Types {
        static final Object ASTRO=registered("com.crist.celestech.registro.ModComponentes","ASTRO");
        static final Object CORE=registered("com.crist.celestech.registro.ModItems","NUCLEO_NEBULOSA");
    }
    private static DataComponentType<?> astro() {
        Object value = Types.ASTRO;
        return value instanceof DataComponentType<?> type ? type : null;
    }
    private static Item core() {
        Object value = Types.CORE;
        return value instanceof Item item ? item : null;
    }
    private static boolean cell(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem().getClass().getName().equals("com.crist.celestech.item.CeldaContencionItem");
    }
    private static int inputSlot(Direction face) {
        if (face == Direction.NORTH || face == Direction.SOUTH) return CORE;
        if (face == Direction.EAST || face == Direction.WEST) return CELL;
        return -1;
    }
    private static boolean fit(IItemHandler handler) {
        return handler != null && handler.getSlots() == 2 && astro() != null && core() != null;
    }
    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner, face) || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT -> inputSlot(face) >= 0 && fit(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face));
            case OUTPUT -> inputSlot(face) >= 0 && fit(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face));
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            case PANEL -> true;
            default -> false;
        };
    }
    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner, face)) return null;
        String route = switch (inputSlot(face)) {
            case CORE -> "stellar core input (native slot 0)";
            case CELL -> "empty containment cell input (native slot 1)";
            default -> "no horizontal input route";
        };
        var handler = owner.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, owner.getBlockPos(), face);
        return "Forge • " + route + ". " + stockReading(handler)
                + " North and south take cores; east and west take empty cells. Outputs release filled cells. "
                + "Configure the native side; cell tier and extraction locks still apply.";
    }

    /** A sided observation, not a claim that the native forge can process or deliver. */
    static String stockReading(IItemHandler handler) {
        if (!fit(handler)) return "Stock unavailable on this native side.";
        ItemStack core = handler.getStackInSlot(CORE);
        ItemStack cell = handler.getStackInSlot(CELL);
        String coreState = core.isEmpty() ? "empty" : "occupied (" + core.getCount() + ")";
        String cellState = cell.isEmpty() ? "empty" :
                cell(cell) ? (cell.has(astro()) ? "filled" : "unfilled") : "other item";
        return "Sided stock: core slot " + coreState + "; cell slot " + cellState + ".";
    }

    /** Preserve native slot numbers and validation, and never let a fitting reverse its flow. */
    static IItemHandler items(IItemHandler original, boolean input, Direction face) {
        return new IItemHandler() {
            private boolean ready() { return fit(original); }
            private boolean exposed(int slot) {
                return ready() && (input ? slot == inputSlot(face) && slot >= 0 : slot == CELL && inputSlot(face) >= 0);
            }
            private boolean validInput(int slot, ItemStack stack) {
                if (!input || !exposed(slot) || stack.isEmpty()) return false;
                var component = astro();
                var nebula = core();
                if (component == null || nebula == null) return false;
                if (slot == CORE && (stack.getItem() != nebula || !stack.has(component))) return false;
                if (slot == CELL && (!cell(stack) || stack.has(component))) return false;
                // Native validation checks the pinned cell type; it also remains authoritative for the core.
                return original.isItemValid(slot, stack);
            }
            private boolean filledCell(ItemStack stack) {
                var component = astro();
                // Output-only native faces can deny all insertion tests. Inspect the actual cell.
                return component!=null && cell(stack) && stack.has(component);
            }
            public int getSlots() { return ready() ? 2 : 0; }
            public ItemStack getStackInSlot(int slot) { return exposed(slot) ? original.getStackInSlot(slot).copy() : ItemStack.EMPTY; }
            public int getSlotLimit(int slot) { return exposed(slot) ? original.getSlotLimit(slot) : 0; }
            public boolean isItemValid(int slot, ItemStack stack) { return validInput(slot, stack); }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return validInput(slot, stack) ? original.insertItem(slot, stack, simulate) : stack;
            }
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (input || !exposed(slot) || amount <= 0 || !filledCell(original.getStackInSlot(slot))) return ItemStack.EMPTY;
                return original.extractItem(slot, amount, simulate);
            }
        };
    }
}
