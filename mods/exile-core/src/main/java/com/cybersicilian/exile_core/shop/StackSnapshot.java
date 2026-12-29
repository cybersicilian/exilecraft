package com.cybersicilian.exile_core.shop;

import java.util.function.IntFunction;
import net.minecraft.world.item.ItemStack;

/** Detect in-place quantity and component changes without relying on a hash or slot notifications. */
public final class StackSnapshot {
    private ItemStack[] saved;

    public boolean changed(int size, IntFunction<ItemStack> get) {
        boolean changed = saved == null || saved.length != size;
        if (changed) saved = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            ItemStack current = get.apply(i);
            if (saved[i] == null || !ItemStack.matches(saved[i], current)) {
                saved[i] = current.copy();
                changed = true;
            }
        }
        return changed;
    }
}
