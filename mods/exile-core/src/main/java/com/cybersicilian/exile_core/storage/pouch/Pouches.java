package com.cybersicilian.exile_core.storage.pouch;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.holder.HolderStore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The parts pouch's hooks into storage, and the holders' ({@link HolderStore}). {@link #SMALL_ITEMS} says what a
 * pouch takes (data, so a new screw or gem joins by tag); {@link #inside} turns the pouches lying in a container into storage of their own, which
 * {@code StockpileService} and the nearby panel add after the container itself. Only containers whose slots can be
 * set hold usable pouches (every chest, barrel, crate and basket here): elsewhere a pouch is just an item.
 */
public final class Pouches {
    /** What a parts pouch holds: screws, bolts, springs, gems, nuggets ({@code data/exile_core/tags/item/small_items.json}). */
    public static final TagKey<Item> SMALL_ITEMS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "small_items"));

    private Pouches() {}

    /**
     * A storage view of each parts pouch lying in {@code host}, then of each holder lying there (a seed packet, a creel:
     * {@link HolderStore}, #2686); empty when there are none.
     */
    public static List<IItemHandler> inside(IItemHandler host) {
        if (!(host instanceof IItemHandlerModifiable m)) return List.of();
        List<IItemHandler> out = null;
        for (int i = 0; i < m.getSlots(); i++) {
            if (!(m.getStackInSlot(i).getItem() instanceof PartsPouchItem)) continue;
            if (out == null) out = new ArrayList<>();
            out.add(new PouchHandler(m, i));
        }
        List<IItemHandler> holders = HolderStore.inside(m);
        if (holders.isEmpty()) return out == null ? List.of() : out;
        if (out == null) return holders;
        out.addAll(holders);
        return out;
    }

    /** {@code hosts} followed by the pouches in each, the order storage walks them in. */
    public static List<IItemHandler> withPouches(List<IItemHandler> hosts) {
        List<IItemHandler> out = new ArrayList<>(hosts);
        for (IItemHandler h : hosts) out.addAll(inside(h));
        return out;
    }
}
