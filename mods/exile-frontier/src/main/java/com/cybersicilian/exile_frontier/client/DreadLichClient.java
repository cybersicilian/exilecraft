package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The Dread Lich's client side beyond his own renderer (#3201): the Roll Call's wraiths draw nothing of their own (the
 * server trails cold wisps along them) until their box model is made.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DreadLichClient {
    private DreadLichClient() {
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DreadLichRegistry.DREAD_WRAITH.get(), NoopRenderer::new);
    }
}
