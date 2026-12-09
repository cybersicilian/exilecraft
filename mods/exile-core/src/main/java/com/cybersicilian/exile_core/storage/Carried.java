package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The goods someone has with them (#1940): their own inventory slots, one level into the containers carried there (a
 * backpack or anything else with an item handler, a shulker-like box, a bundle), and the storage that travels with
 * them ({@link PackAnimals#hauled}: what they ride, lead or draw, and a contraption they ride), also one level into
 * the containers inside it. Read-only: the stacks returned are for counting, never for changing.
 */
public final class Carried {
    private Carried() {}

    /** Every stack {@code p} has with them, each container's contents listed after it. */
    public static List<ItemStack> goods(Player p) {
        List<ItemStack> out = pack(p);
        for (PackAnimals.MobileStorage hauled : PackAnimals.hauled(p)) {
            IItemHandler h = hauled.handler();
            for (int i = 0; i < h.getSlots(); i++) add(h.getStackInSlot(i), out);
        }
        return out;
    }

    /** What {@code p} carries on their person: their inventory and one level into its containers. Client-safe. */
    public static List<ItemStack> pack(Player p) {
        List<ItemStack> out = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) add(inv.getItem(i), out);
        return out;
    }

    private static void add(ItemStack s, List<ItemStack> out) {
        if (s.isEmpty()) return;
        out.add(s);
        for (ItemStack in : inside(s)) {
            if (!in.isEmpty()) out.add(in);
        }
    }

    /** What an item holds, one level deep: its item handler, else its container or bundle contents; none for the rest. */
    public static List<ItemStack> inside(ItemStack s) {
        IItemHandler h = s.getCapability(Capabilities.ItemHandler.ITEM);
        List<ItemStack> out = new ArrayList<>();
        if (h != null) {
            for (int i = 0; i < h.getSlots(); i++) out.add(h.getStackInSlot(i));
            return out;
        }
        ItemContainerContents box = s.get(DataComponents.CONTAINER);
        if (box != null) box.nonEmptyItemsCopy().forEach(out::add);
        BundleContents bundle = s.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) bundle.items().forEach(out::add);
        return out;
    }
}
