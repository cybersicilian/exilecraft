package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Angler branch's own tackle (Fishing, #1061):
 * <ul>
 *   <li>Lure ({@code exile_core:lure}, Lure Making, Fishing 30, #1151): a tied fly that sits in a rod's bait slot and
 *       needs no bait. Tide's fork wears damageable bait instead of eating it (FORK.md, change 8), so a lure lasts
 *       {@value #LURE_WEAR} fish; its bait stats are Tide data ({@code data/tide/bait/exile_core/lure.json}). It clips
 *       onto a rod only for an angler with the node ({@code exile/perk_uses/tide.json}); tied and mended at the
 *       workbench ({@code recipe/lure.json}, {@code recipe/lure_mend.json}).</li>
 * </ul>
 */
public final class Tackle {
    /** Fish a lure brings in before it is worn out (Ian, 30 Nov: "about 64 casts"). */
    public static final int LURE_WEAR = 64;

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredItem<Item> LURE = ITEMS.registerSimpleItem("lure", new Item.Properties().durability(LURE_WEAR));

    private Tackle() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(LURE);
        });
    }
}
