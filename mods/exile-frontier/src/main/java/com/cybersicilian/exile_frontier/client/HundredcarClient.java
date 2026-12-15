package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The Hundredcar's renderers (#3078), kept beside {@link FrontierClient} rather than in it: the head draws the whole
 * train ({@link HundredcarRenderer}); a car's or a coupling's box is only something to strike, and draws nothing.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HundredcarClient {
    private HundredcarClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HundredcarRegistry.HUNDREDCAR.get(), HundredcarRenderer::new);
        event.registerEntityRenderer(HundredcarRegistry.CAR.get(), NoopRenderer::new);
        event.registerEntityRenderer(HundredcarRegistry.COUPLING.get(), NoopRenderer::new);
    }
}
