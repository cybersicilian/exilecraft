package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.wardens.WardenEntity;
import com.cybersicilian.exile_frontier.wardens.WardenParts;
import com.cybersicilian.exile_frontier.wardens.Wardens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Artificer automata's renderers (#3486), as {@link WildClient} draws the wild fauna: the family shares one model
 * and its clips ({@code vigilator}), each form wears its own skin ({@code textures/entity/<form>.png}, with its
 * {@code _cracks} and {@code _glowmask} beside it) at its own scale ({@link WardenParts}), and a broken zone hides
 * by {@link BossWear}. A form's skin leaves the parts it does not carry clear. The model and skins are stand-ins
 * ({@code tools/textures/artificer_wardens.py}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WardenClient {
    private WardenClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Wardens.WINDER.get(), c -> new BossGeoRenderer<>(c, new Model(), 0.2F)
                .withScale(WardenParts.WINDER_SCALE));
        event.registerEntityRenderer(Wardens.WATCHLAMP.get(), c -> new BossGeoRenderer<>(c, new Model(), 0.4F)
                .withScale(WardenParts.WATCHLAMP_SCALE));
        event.registerEntityRenderer(Wardens.USHER.get(), c -> new BossGeoRenderer<>(c, new Model(), 0.5F)
                .withScale(WardenParts.USHER_SCALE));
        event.registerEntityRenderer(Wardens.DOORWARD.get(), c -> new BossGeoRenderer<>(c, new Model(), 0.8F)
                .withScale(WardenParts.DOORWARD_SCALE));
    }

    /** The family's model and clips, the form's own skin. */
    private static final class Model extends DefaultedEntityGeoModel<WardenEntity> {
        Model() {
            super(ExileFrontier.id("vigilator"));
        }

        @Override
        public ResourceLocation getTextureResource(WardenEntity warden) {
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(warden.getType());
            return type.withPath(p -> "textures/entity/" + p + ".png");
        }

        @Override
        public void setCustomAnimations(WardenEntity warden, long instanceId, AnimationState<WardenEntity> state) {
            super.setCustomAnimations(warden, instanceId, state);
            // The forms share one baked model: every form's part is set each frame, so a stump one form showed is
            // hidden again for the next (a zone this form has not got reads as whole).
            BossWear.apply(this, warden.parts(), WardenParts.KEY, WardenParts.LAMP, WardenParts.ARM, WardenParts.CELL);
        }
    }
}
