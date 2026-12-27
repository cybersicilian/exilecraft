package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Multiblock plans (#2376): every Exile multiblock as a MineTorio blueprint page, laid out as ghosts and built by hand
 * from Act 1. Installed only when both Exile Core (the definitions) and MineTorio (the preview and ghosts) load.
 */
public final class Plans {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCompat.MOD_ID);
    public static final DeferredItem<PlanItem> PLAN = ITEMS.registerItem("multiblock_plan", PlanItem::new, new Item.Properties().stacksTo(1));

    private Plans() {}

    public static boolean active() {
        ModList mods = ModList.get();
        return mods.isLoaded("exile_core") && mods.isLoaded("minetorio");
    }

    public static void install(IEventBus modBus) {
        ITEMS.register(modBus);
        DroneOrders.install(modBus);
        modBus.addListener(PlanNetwork::register);   // the page picker (#2429)
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PLAN.get());
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(PlanGameTest.class));
    }
}
