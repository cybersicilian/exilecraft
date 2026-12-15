package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Thanok's overseers and collared hands are drawn by the one character engine (guard, merchant and miner clothes). */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ThanokClient {
    private ThanokClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ThanokInit.OVERSEER.get(), FolkRenderer::of);
        event.registerEntityRenderer(ThanokInit.FACTOR.get(), FolkRenderer::of);
        event.registerEntityRenderer(ThanokInit.BONDSMAN.get(), FolkRenderer::of);
    }
}
