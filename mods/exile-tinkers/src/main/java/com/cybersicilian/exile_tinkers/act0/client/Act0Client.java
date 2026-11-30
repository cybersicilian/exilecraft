package com.cybersicilian.exile_tinkers.act0.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Act 0's client side: the knapping surface's and the carving's renderers. */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class Act0Client {
    private Act0Client() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Act0.KNAP_SURFACE_ENTITY.get(), KnapSurfaceRenderer::new);
        event.registerBlockEntityRenderer(Act0.CARVING_ENTITY.get(), CarvingRenderer::new);
    }
}
