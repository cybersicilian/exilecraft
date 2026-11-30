package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.compat.pack.PackHosting;
import com.cybersicilian.exile_core.inventory.PackRows;
import net.neoforged.bus.api.IEventBus;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;

/**
 * Sophisticated Backpacks (3.26.23) as packs. A worn backpack hosts the inventory in its own menu, every upgrade, tab
 * and control native ({@link PackHosting}); its storage is also the pack rows ({@link PackRows}) wherever those are
 * read. The entry point for everything that names Sophisticated (this class and {@code compat/pack}); loaded only with
 * it.
 */
public final class SophisticatedPacks {
    private SophisticatedPacks() {}

    public static void init(IEventBus modBus) {
        PackHosting.init(modBus);
        PackRows.backend(stack -> stack.getItem() instanceof BackpackItem
                ? BackpackWrapper.fromStack(stack).getInventoryHandler() : null);
    }
}
