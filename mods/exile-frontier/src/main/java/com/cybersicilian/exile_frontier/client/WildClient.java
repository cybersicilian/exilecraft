package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.wilds.KiteEntity;
import com.cybersicilian.exile_frontier.wilds.RootlingEntity;
import com.cybersicilian.exile_frontier.wilds.SkinkEntity;
import com.cybersicilian.exile_frontier.wilds.StonewaspEntity;
import com.cybersicilian.exile_frontier.wilds.ThornbackEntity;
import com.cybersicilian.exile_frontier.wilds.WildBeast;
import com.cybersicilian.exile_frontier.wilds.WildFauna;
import com.cybersicilian.exile_frontier.wilds.WildParts;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The wild fauna's renderers (#2487), as {@link MoonClient} draws the Moon's: each form has its own model, clips and
 * skin under its entity type's name ({@code geo/entity/<form>.geo.json}, built by {@code tools/textures/mobs.py}) at its
 * own scale ({@link WildParts}), and a broken zone hides by {@link BossWear}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildClient {
    private WildClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WildFauna.WALL_SKINK.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>(WildFauna.WALL_SKINK.getId()), 0.4F));
        event.registerEntityRenderer(WildFauna.CANYON_LEAPER.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>(WildFauna.CANYON_LEAPER.getId()), 0.45F)
                .withScale(WildParts.LEAPER_SCALE));
        event.registerEntityRenderer(WildFauna.GLOOM_SKINK.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>(WildFauna.GLOOM_SKINK.getId()), 0.6F)
                .withScale(WildParts.GLOOM_SCALE));
        event.registerEntityRenderer(WildFauna.ROOTLING.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>(WildFauna.ROOTLING.getId()), 0.3F));
        event.registerEntityRenderer(WildFauna.ROOTLING_MENDER.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>(WildFauna.ROOTLING_MENDER.getId()), 0.3F));
        event.registerEntityRenderer(WildFauna.STUMP_BRUTE.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>(WildFauna.STUMP_BRUTE.getId()), 0.6F)
                .withScale(WildParts.BRUTE_SCALE));
        event.registerEntityRenderer(WildFauna.THORNBACK.get(), c -> new BossGeoRenderer<>(c, new Model<ThornbackEntity>(WildFauna.THORNBACK.getId()), 0.45F));
        event.registerEntityRenderer(WildFauna.QUILLCASTER.get(), c -> new BossGeoRenderer<>(c, new Model<ThornbackEntity>(WildFauna.QUILLCASTER.getId()), 0.5F)
                .withScale(WildParts.QUILLCASTER_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_GRUB.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>(WildFauna.STONEWASP_GRUB.getId()), 0.2F)
                .withScale(WildParts.GRUB_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_WARDER.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>(WildFauna.STONEWASP_WARDER.getId()), 0.7F)
                .withScale(WildParts.WARDER_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_SPITTER.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>(WildFauna.STONEWASP_SPITTER.getId()), 0.5F));
        event.registerEntityRenderer(WildFauna.ASHPICKER.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>(WildFauna.ASHPICKER.getId()), 0.2F)
                .withScale(WildParts.ASHPICKER_SCALE));
        event.registerEntityRenderer(WildFauna.PYRE_KITE.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>(WildFauna.PYRE_KITE.getId()), 0.4F));
        event.registerEntityRenderer(WildFauna.BONEBREAKER.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>(WildFauna.BONEBREAKER.getId()), 0.6F)
                .withScale(WildParts.BONEBREAKER_SCALE));
    }

    /** A form's own model, skin and clips, all under its entity type's name. */
    private static final class Model<T extends WildBeast> extends DefaultedEntityGeoModel<T> {
        Model(ResourceLocation form) {
            super(form);
        }

        @Override
        public void setCustomAnimations(T beast, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(beast, instanceId, state);
            BossWear.apply(this, beast.parts());
        }
    }
}
