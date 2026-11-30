package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Travelers are drawn like townsfolk, by Commons' layered {@link FolkRenderer}: their outfits are this mod's
 * {@code exile_looks/travellers.json} (merchant, refugee, pilgrim), merged with Commons' bodies and hair.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RoadsClient {
    private RoadsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RoadsInit.PEDDLER.get(), FolkRenderer::new);
        event.registerEntityRenderer(RoadsInit.WAYFARER.get(), FolkRenderer::new);
    }
}
