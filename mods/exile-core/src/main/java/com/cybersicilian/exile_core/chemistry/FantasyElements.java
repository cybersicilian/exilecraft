package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The six invented elements of the Chemist's Chart's row 8 (#34): one canonical dust each, tagged {@code c:dusts/<name>}.
 * Isolating means first obtaining the dust (chart.json "canonical"). Where each drops is each Reach's own content.
 */
public final class FantasyElements {
    /** Symbol to name, in chart order. */
    public static final Map<String, String> ELEMENTS = new LinkedHashMap<>();
    static {
        ELEMENTS.put("Rs", "resonium");
        ELEMENTS.put("Tn", "tensium");
        ELEMENTS.put("Py", "pyrrhium");
        ELEMENTS.put("Fg", "fulgurium");
        ELEMENTS.put("Px", "prismium");
        ELEMENTS.put("Nl", "nullium");
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final Map<String, DeferredItem<Item>> DUSTS = new LinkedHashMap<>();
    static {
        ELEMENTS.values().forEach(n -> DUSTS.put(n, ITEMS.registerSimpleItem(n + "_dust")));
    }

    private FantasyElements() {}

    public static void init(IEventBus modBus) { ITEMS.register(modBus); }
}
