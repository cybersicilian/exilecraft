package com.cybersicilian.exile_core.compat.pack;

import com.cybersicilian.exile_core.storage.StorageRules;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

/**
 * The chest rule on a placed backpack (#2647, design bible: Storage; ledger {@code mechanic:placed_backpack_blocks}):
 * set down, a backpack is a container and refuses placeable blocks like a chest; worn, it carries them (#95). The
 * placed backpack's block entity marks its inventory handler each time it hands out its wrapper
 * ({@code mixin/compat/pack/PlacedBackpackMarkMixin}), and the handler's item check asks here
 * ({@code PlacedBackpackItemsOnlyMixin}), so menus, hoppers, pipes and the backpack's own upgrades all follow. The
 * set is weak: a handler goes with its wrapper when the backpack is picked up, and the worn one is a new handler.
 */
public final class PlacedPacks {
    private static final Set<InventoryHandler> PLACED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private PlacedPacks() {}

    public static void mark(InventoryHandler handler) {
        if (handler != null) PLACED.add(handler);
    }

    /** True when {@code handler} belongs to a placed backpack and the chest rule turns {@code stack} away. */
    public static boolean refuses(InventoryHandler handler, ItemStack stack) {
        return StorageRules.refusedInItemStorage(stack) && PLACED.contains(handler);
    }
}
