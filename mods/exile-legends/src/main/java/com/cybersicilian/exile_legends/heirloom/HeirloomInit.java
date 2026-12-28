package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers {@code exile_legends:heirloom} and its client sprite renderer (#3286). */
public final class HeirloomInit {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredItem<HeirloomItem> HEIRLOOM = ITEMS.registerItem("heirloom",
            HeirloomItem::new, new Item.Properties().stacksTo(1));

    private HeirloomInit() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HeirloomPowers::use);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HeirloomPowers::tooltip);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(RegaliaVerbsGameTest.class));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(HEIRLOOM.get());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.cybersicilian.exile_legends.heirloom.client.HeirloomClient.init(modBus);
        }
    }
}
