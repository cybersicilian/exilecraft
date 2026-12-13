package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Archon's own registers (docs/bosses/22-archon.md § Drops; #3223): the key he drops. His entity and its pattern
 * stay in the Frontier's main registry, where slice 1 put them; {@code ExileFrontier} calls {@link #register}.
 */
public final class ArchonRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** The Archon's Key, one per world, on his first fall: used on a Wake Hall pod it sets the pods to the Recurrence. */
    public static final DeferredItem<ArchonKeyItem> ARCHON_KEY = ITEMS.registerItem("archon_key", ArchonKeyItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    private ArchonRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ArchonRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(ARCHON_KEY.get());
    }
}
