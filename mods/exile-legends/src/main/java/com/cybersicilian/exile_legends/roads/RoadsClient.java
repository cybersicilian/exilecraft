package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Travelers are drawn like townsfolk, by Commons' {@link FolkRenderer}: cast as townsfolk are, in the clothes of
 * {@code exile_looks/travellers.json} (merchant, refugee, pilgrim).
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RoadsClient {
    private RoadsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RoadsInit.PEDDLER.get(), FolkRenderer::of);
        event.registerEntityRenderer(RoadsInit.WAYFARER.get(), FolkRenderer::of);
        if (RoadsInit.TREAD_TRADER != null) event.registerEntityRenderer(RoadsInit.TREAD_TRADER.get(), FolkRenderer::of);
    }
}
