package com.cybersicilian.exile_core.research;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The research kits (#1145; docs/simulation-engine.md "Research", docs/progression/families/factory-sim.md): one kit
 * per act, which Manifold's lab ({@code manifold:lab}) eats to research the act's technologies
 * ({@code data/exile/technology/}). Each kit's only recipe is Create sequenced assembly, so only a line makes it; the
 * recipes and technologies are written by {@code tools/progression/generators/research/gen_research.py} from
 * {@code research.json}, which also names each kit's act and materials. Act 5 has no kit of its own: its technologies
 * cost foundry kits. {@link #INCOMPLETE} is the transitional item every kit's assembly carries.
 */
public final class ResearchKits {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** Kits by act, in act order. */
    public static final Map<Integer, DeferredItem<Item>> BY_ACT = new LinkedHashMap<>();
    public static final DeferredItem<Item> BRASS = kit(1, "brass_kit");
    public static final DeferredItem<Item> SHARDGLASS = kit(2, "shardglass_kit");
    public static final DeferredItem<Item> GEARWORK = kit(3, "gearwork_kit");
    public static final DeferredItem<Item> FOUNDRY = kit(4, "foundry_kit");
    public static final DeferredItem<Item> ECHO = kit(6, "echo_kit");
    public static final DeferredItem<Item> STAR = kit(7, "star_kit");
    public static final DeferredItem<Item> SEAL = kit(8, "seal_kit");
    public static final DeferredItem<Item> ORBIT = kit(9, "orbit_kit");
    public static final DeferredItem<Item> INCOMPLETE = ITEMS.registerSimpleItem("incomplete_research_kit");

    private ResearchKits() {}

    private static DeferredItem<Item> kit(int act, String name) {
        DeferredItem<Item> item = ITEMS.registerSimpleItem(name);
        BY_ACT.put(act, item);
        return item;
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) BY_ACT.values().forEach(e::accept);
        });
    }
}
