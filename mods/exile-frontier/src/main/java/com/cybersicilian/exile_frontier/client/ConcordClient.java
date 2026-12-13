package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.concord.ConcordRegistry;
import com.cybersicilian.exile_frontier.client.model.ConcordEngineGeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Concord Engine's renderer (#2074), kept beside {@link FrontierClient} rather than in it. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ConcordClient {
    private ConcordClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ConcordRegistry.CONCORD_ENGINE.get(),
                c -> new BossGeoRenderer<>(c, new ConcordEngineGeoModel(), 0.0F));
    }
}
