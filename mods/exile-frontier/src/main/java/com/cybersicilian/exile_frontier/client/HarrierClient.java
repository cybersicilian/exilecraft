package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry;
import com.cybersicilian.exile_frontier.boss.harrier.MerlinEntity;
import com.cybersicilian.exile_frontier.client.model.IronHarrierGeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** The Iron Harrier's renderers (#3001), kept beside {@link FrontierClient} rather than in it. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HarrierClient {
    private HarrierClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HarrierRegistry.IRON_HARRIER.get(),
                c -> new BossGeoRenderer<>(c, new IronHarrierGeoModel(), 3.0F));
        event.registerEntityRenderer(HarrierRegistry.HARRIER_BOMB.get(), c -> new BossShotRenderer<>(c, "harrier_bomb"));
        event.registerEntityRenderer(HarrierRegistry.MERLIN.get(), c -> new BossGeoRenderer<>(c,
                new DefaultedEntityGeoModel<MerlinEntity>(ExileFrontier.id("merlin"), false), 0.2F));
    }
}
