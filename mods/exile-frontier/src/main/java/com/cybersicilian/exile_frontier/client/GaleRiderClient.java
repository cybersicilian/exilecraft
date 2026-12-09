package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.galerider.GaleRiderEntity;
import com.cybersicilian.exile_frontier.galerider.GaleRiders;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gale-rider's renderer (#2702), kept beside {@link FrontierClient} rather than in it: {@code geo/entity/gale_rider}
 * with its clips and skin ({@code textures/entity/gale_rider.png}, its {@code _cracks} and {@code _glowmask} beside
 * it). Broken wings hide and show their stumps by {@link BossWear}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GaleRiderClient {
    private GaleRiderClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GaleRiders.GALE_RIDER.get(), c -> new BossGeoRenderer<>(c, new Model(), 0.0F));
    }

    private static final class Model extends DefaultedEntityGeoModel<GaleRiderEntity> {
        Model() {
            super(ExileFrontier.id("gale_rider"));
        }

        @Override
        public void setCustomAnimations(GaleRiderEntity rider, long instanceId, AnimationState<GaleRiderEntity> state) {
            super.setCustomAnimations(rider, instanceId, state);
            BossWear.apply(this, rider.parts());
        }
    }
}
