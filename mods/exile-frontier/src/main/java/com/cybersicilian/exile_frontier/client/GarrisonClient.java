package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.kaplan.KeepGarrison;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Kaplan's colliers (#1944) are drawn by the shared look kit, as townsfolk are: no art of their own. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GarrisonClient {
    private GarrisonClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(KeepGarrison.COLLIER.get(), FolkRenderer::of);
        event.registerEntityRenderer(KeepGarrison.BAILEY_CLAMP.get(), BaileyClampRenderer::new); // a clamp's heart (#1942)
    }
}
