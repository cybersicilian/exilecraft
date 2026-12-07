package com.cybersicilian.exile_tinkers.compat.client;

import com.cybersicilian.exile_core.ui.client.ScreenAreas;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.mantle.client.screen.MultiModuleScreen;

/**
 * Tinkers' stations draw panels outside their window (the Tinker Station's tool picker, a neighbouring chest), the
 * same areas they hand JEI to keep clear. Exile Core's purse steps past them through {@link ScreenAreas}.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TinkersScreenAreas {
    private TinkersScreenAreas() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        ScreenAreas.register(s -> s instanceof MultiModuleScreen<?> m ? m.getModuleAreas() : null);
    }
}
