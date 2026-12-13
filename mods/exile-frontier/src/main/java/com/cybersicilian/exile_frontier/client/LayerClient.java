package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The layered fights' projectiles (#2292, #2293, #2295, #734), kept beside {@link FrontierClient}: each is drawn as
 * the particle trail its server sends until its own model is made (#2065), as the Archon's frost pattern is.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LayerClient {
    private LayerClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LayerRegistry.SOUL_SKULL.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.ASH_SKULL.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.SEVERED_ASH_HEAD.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.SEVERED_SOUL_HEAD.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.BREATH_BOLT.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.SEAL_HARPOON.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.FALLING_STAR.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.GUST_BOLT.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.BOG_ARROW.get(), NoopRenderer::new);
        event.registerEntityRenderer(LayerRegistry.SUN_EMBER.get(), NoopRenderer::new);
    }
}
