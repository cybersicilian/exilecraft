package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Putting into and taking from a store whose places you point at (the ammo stores, a bench's shelf; #1838): no screen,
 * what you hold goes where you point, and an empty hand takes back the stack you point at.
 */
public final class Places {
    private Places() {}

    /**
     * Puts as much of {@code held} as fits into place {@code at}, then the places holding the same, then empty ones;
     * returns how many went in (taken from {@code held} unless the player builds in creative).
     */
    public static int put(Container c, int at, ItemStack held, Player player) {
        int before = held.getCount();
        ItemStack left = held.copy();
        List<Integer> order = new ArrayList<>(List.of(at));
        int size = c.getContainerSize();
        for (int i = 0; i < size; i++) if (i != at && ItemStack.isSameItemSameComponents(c.getItem(i), held)) order.add(i);
        for (int i = 0; i < size; i++) if (c.getItem(i).isEmpty()) order.add(i);
        for (int i : order) {
            if (left.isEmpty()) break;
            ItemStack there = c.getItem(i);
            if (!c.canPlaceItem(i, left) || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, left)) continue;
            int room = Math.min(c.getMaxStackSize(), left.getMaxStackSize()) - there.getCount();
            int n = Math.min(room, left.getCount());
            if (n <= 0) continue;
            if (there.isEmpty()) c.setItem(i, left.copyWithCount(n));
            else {
                there.grow(n);
                c.setChanged();
            }
            left.shrink(n);
        }
        int moved = before - left.getCount();
        if (!player.getAbilities().instabuild) held.shrink(moved);
        return moved;
    }

    /** Takes the stack in place {@code at}, or, when that is empty, the first stack there is; empty when it holds nothing. */
    public static ItemStack take(Container c, int at) {
        for (int i = 0; i < c.getContainerSize() && c.getItem(at).isEmpty(); i++) if (!c.getItem(i).isEmpty()) at = i;
        return c.removeItem(at, c.getItem(at).getCount());
    }
}
