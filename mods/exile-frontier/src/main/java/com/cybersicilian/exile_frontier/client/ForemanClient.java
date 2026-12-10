package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRegistry;
import com.cybersicilian.exile_frontier.boss.foreman.RiggerEntity;
import com.cybersicilian.exile_frontier.client.model.CraneForemanGeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** The Crane Foreman's renderers (#3000), kept beside {@link FrontierClient} rather than in it. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForemanClient {
    private ForemanClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ForemanRegistry.CRANE_FOREMAN.get(),
                c -> new BossGeoRenderer<>(c, new CraneForemanGeoModel(), 3.5F));
        event.registerEntityRenderer(ForemanRegistry.GIRDER.get(), c -> new BossShotRenderer<>(c, "girder"));
        event.registerEntityRenderer(ForemanRegistry.RIGGER.get(), c -> new BossGeoRenderer<>(c,
                new DefaultedEntityGeoModel<RiggerEntity>(ExileFrontier.id("rigger"), false), 0.4F));
    }
}
