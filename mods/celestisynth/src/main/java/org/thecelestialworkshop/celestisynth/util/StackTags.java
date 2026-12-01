package org.thecelestialworkshop.celestisynth.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.function.Consumer;

/**
 * Upstream kept weapon state in the stack's NBT ({@code getOrCreateTag()}). In 1.21 that is the
 * {@code minecraft:custom_data} component; these helpers read a copy and write back through the component.
 */
public final class StackTags {
    private StackTags() {
    }

    /** A copy of the stack's custom data; edits to it don't reach the stack (use {@link #update}). */
    public static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static void update(ItemStack stack, Consumer<CompoundTag> edit) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, edit);
    }

    /** A copy of one compound child of the custom data (empty when absent). */
    public static CompoundTag readElement(ItemStack stack, String key) {
        return read(stack).getCompound(key);
    }

    /** Edits one compound child of the custom data and writes it back to the stack. */
    public static void updateElement(ItemStack stack, String key, Consumer<CompoundTag> edit) {
        update(stack, root -> {
            CompoundTag child = root.getCompound(key);
            edit.accept(child);
            root.put(key, child);
        });
    }

    /** A write-through view of a compound child, standing in for upstream's {@code getOrCreateTagElement}. */
    public static Element element(ItemStack stack, String key) {
        return new Element(stack, key);
    }

    /**
     * Every read sees the stack's current data and every write goes back to the stack as a new
     * component value, so stack copies never share state and changes sync like any component edit.
     */
    public record Element(ItemStack stack, String key) {
        public CompoundTag snapshot() {
            return readElement(stack, key);
        }

        public void edit(Consumer<CompoundTag> edit) {
            updateElement(stack, key, edit);
        }

        /** Removes the whole element (upstream cleared its key set in place). */
        public void clear() {
            update(stack, root -> root.remove(key));
        }

        public boolean contains(String k) {
            return snapshot().contains(k);
        }

        public int getInt(String k) {
            return snapshot().getInt(k);
        }

        public float getFloat(String k) {
            return snapshot().getFloat(k);
        }

        public double getDouble(String k) {
            return snapshot().getDouble(k);
        }

        public boolean getBoolean(String k) {
            return snapshot().getBoolean(k);
        }

        public String getString(String k) {
            return snapshot().getString(k);
        }

        public void putInt(String k, int v) {
            edit(t -> t.putInt(k, v));
        }

        public void putFloat(String k, float v) {
            edit(t -> t.putFloat(k, v));
        }

        public void putDouble(String k, double v) {
            edit(t -> t.putDouble(k, v));
        }

        public void putBoolean(String k, boolean v) {
            edit(t -> t.putBoolean(k, v));
        }

        public void putString(String k, String v) {
            edit(t -> t.putString(k, v));
        }

        public void remove(String k) {
            edit(t -> t.remove(k));
        }
    }
}
