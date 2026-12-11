package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The half-built tier parts a Create sequenced-assembly line carries between its steps (GTNH-style parts,
 * tools/progression/gtnh.json). Each line makes more of its part than the hand grid does, which is the line's reward.
 * Their own items, never the finished part, so a half-built one cannot stand in for a whole one.
 */
public final class AssemblyKits {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredItem<Item> INCOMPLETE_ELECTRON_TUBE = ITEMS.registerSimpleItem("incomplete_electron_tube");
    public static final DeferredItem<Item> INCOMPLETE_CAPACITOR = ITEMS.registerSimpleItem("incomplete_capacitor");

    private AssemblyKits() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
