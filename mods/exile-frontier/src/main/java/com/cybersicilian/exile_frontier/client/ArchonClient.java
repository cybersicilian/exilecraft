package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The client side of the Archon's own registers ({@link ArchonRegistry}; #3112): his Spent Iterations' renderer. His
 * own renderer and his pattern's are with the Frontier's other bosses in {@link FrontierClient}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ArchonClient {
    private ArchonClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArchonRegistry.SPENT_ITERATION.get(), SpentIterationRenderer::new);
    }
}
