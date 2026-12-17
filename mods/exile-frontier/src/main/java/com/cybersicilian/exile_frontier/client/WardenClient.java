package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.wardens.WardenEntity;
import com.cybersicilian.exile_frontier.wardens.WardenParts;
import com.cybersicilian.exile_frontier.wardens.Wardens;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Artificer automata's renderers (#3486), as {@link WildClient} draws the wild fauna: each form has its own model,
 * clips and skin under its entity type's name ({@code geo/entity/<form>.geo.json}, built by
 * {@code tools/textures/mobs.py}) at its own scale ({@link WardenParts}), and a broken zone hides by {@link BossWear}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WardenClient {
    private WardenClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Wardens.WINDER.get(), c -> new BossGeoRenderer<>(c, new Model(Wardens.WINDER.getId()), 0.2F)
                .withScale(WardenParts.WINDER_SCALE));
        event.registerEntityRenderer(Wardens.WATCHLAMP.get(), c -> new BossGeoRenderer<>(c, new Model(Wardens.WATCHLAMP.getId()), 0.4F)
                .withScale(WardenParts.WATCHLAMP_SCALE));
        event.registerEntityRenderer(Wardens.USHER.get(), c -> new BossGeoRenderer<>(c, new Model(Wardens.USHER.getId()), 0.5F)
                .withScale(WardenParts.USHER_SCALE));
        event.registerEntityRenderer(Wardens.DOORWARD.get(), c -> new BossGeoRenderer<>(c, new Model(Wardens.DOORWARD.getId()), 0.8F)
                .withScale(WardenParts.DOORWARD_SCALE));
    }

    /** A form's own model, skin and clips, all under its entity type's name. */
    private static final class Model extends DefaultedEntityGeoModel<WardenEntity> {
        Model(ResourceLocation form) {
            super(form);
        }

        @Override
        public void setCustomAnimations(WardenEntity warden, long instanceId, AnimationState<WardenEntity> state) {
            super.setCustomAnimations(warden, instanceId, state);
            BossWear.apply(this, warden.parts());
        }
    }
}
