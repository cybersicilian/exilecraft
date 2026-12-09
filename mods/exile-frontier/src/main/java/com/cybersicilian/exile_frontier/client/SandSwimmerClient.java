package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.sandswimmer.SandSwimmerEntity;
import com.cybersicilian.exile_frontier.sandswimmer.SandSwimmers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The sand-swimmer's renderer (#2183), kept beside {@link FrontierClient} rather than in it: the shared model
 * ({@link SandSwimmers#MODEL}) drawn at the young's size. Stand-in: the Mare Lurker's geometry, clips and skin
 * ({@code textures/entity/mare_lurker.png}, its {@code _cracks} beside it) until the swimmer has its own; the sand
 * boss will draw the same model at its own size.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SandSwimmerClient {
    private SandSwimmerClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SandSwimmers.SAND_SWIMMER.get(),
                c -> new BossGeoRenderer<>(c, new Model(), 0.6F).withScale(SandSwimmers.YOUNG_SCALE));
    }

    private static final class Model extends DefaultedEntityGeoModel<SandSwimmerEntity> {
        Model() {
            super(ExileFrontier.id(SandSwimmers.MODEL));
        }

        @Override
        public void setCustomAnimations(SandSwimmerEntity swimmer, long instanceId, AnimationState<SandSwimmerEntity> state) {
            super.setCustomAnimations(swimmer, instanceId, state);
            BossWear.apply(this, swimmer.parts());
        }
    }
}
