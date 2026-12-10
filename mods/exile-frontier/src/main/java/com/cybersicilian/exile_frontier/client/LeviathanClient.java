package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRegistry;
import com.cybersicilian.exile_frontier.client.model.SapperLeviathanGeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Sapper Leviathan's renderers (#2999), kept beside {@link FrontierClient} rather than in it. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LeviathanClient {
    private LeviathanClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LeviathanRegistry.SAPPER_LEVIATHAN.get(),
                c -> new BossGeoRenderer<>(c, new SapperLeviathanGeoModel(), 3.0F));
        event.registerEntityRenderer(LeviathanRegistry.GORGE_CLOD.get(), c -> new BossShotRenderer<>(c, "gorge_clod"));
    }
}
