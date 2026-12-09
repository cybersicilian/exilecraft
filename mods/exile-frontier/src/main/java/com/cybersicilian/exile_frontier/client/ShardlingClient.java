package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.SplinterlingGeoModel;
import com.cybersicilian.exile_frontier.dissonance.Shardlings;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The shardling's renderer (#2182), kept beside {@link FrontierClient} rather than in it. Stand-in: the splinterling's
 * model, clips and skin ({@link SplinterlingGeoModel}) until the shardling has its own.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ShardlingClient {
    private ShardlingClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Shardlings.SHARDLING.get(), c -> new BossGeoRenderer<>(c, new SplinterlingGeoModel(), 0.4F));
    }
}
