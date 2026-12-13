package com.cybersicilian.exile_core.crafting;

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
 * The metal family's item forms that no mod in the pack has (#1826; design rules 5 and 6, logical completion): dust,
 * rod, wire and gear for the pack's metals, registered from one table as {@code exile_core:<metal>_<form>}. The same
 * table drives {@code tools/textures/metal_family.py}, which writes each one's icon, model, name, {@code #c:} tag,
 * recipe, ledger row and family-manifest member, and whose {@code --check} fails when the two tables differ. Plain
 * items: what they are for is all in data.
 */
public final class MetalFamily {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    /** Every form by its path ({@code tin_rod}), in table order. */
    public static final Map<String, DeferredItem<Item>> ALL = new LinkedHashMap<>();

    static {
        row("copper", "gear");
        row("tin", "dust", "rod", "wire", "gear");
        row("zinc", "dust", "rod", "wire", "gear");
        row("lead", "rod", "wire", "gear");
        row("silver", "rod", "wire", "gear");
        row("gold", "gear");
        row("iron", "gear");
        row("bronze", "dust", "rod", "wire", "gear");
        row("brass", "dust", "wire");
        row("steel", "dust", "rod", "gear");
        row("cast_iron", "dust", "rod", "wire", "gear");
    }

    private MetalFamily() {}

    private static void row(String metal, String... forms) {
        for (String form : forms) {
            String path = metal + "_" + form;
            ALL.put(path, ITEMS.registerSimpleItem(path));
        }
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) ALL.values().forEach(i -> e.accept(i.get()));
        });
    }
}
