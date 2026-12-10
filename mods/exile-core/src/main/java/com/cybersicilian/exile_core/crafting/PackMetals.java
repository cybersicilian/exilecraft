package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's own metals that no boss mod or tech mod makes, registered by Exile Core beside its materials table
 * ({@code exile_core/exile/materials/materials.json}; Ian on #934). Each is a plain ingot under {@code #c:ingots/<id>}:
 * its recipe is data, and Exile Tinkers turns it into a Tinkers material by that tag.
 */
public final class PackMetals {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /**
     * Verdigris alloy (Act 3): copper mixed with verdigris in a heated Create mixer, the verdigris scraped off the
     * Mossback Engine or crushed from the Verdigris Wilds' patina copper. Its Tinkers trait is Sunfed.
     */
    public static final DeferredItem<Item> VERDIGRIS_ALLOY_INGOT = ITEMS.registerSimpleItem("verdigris_alloy_ingot");

    private PackMetals() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            for (DeferredItem<Item> item : List.of(VERDIGRIS_ALLOY_INGOT)) e.accept(item.get());
        });
    }
}
