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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The wild fauna's renderers (#2487), as {@link MoonClient} draws the Moon's: each family shares one model and its
 * clips ({@code wall_skink}, {@code rootling}, {@code thornback}, {@code stonewasp}, {@code ash_kite}), each form wears
 * its own skin ({@code textures/entity/<form>.png}, with its {@code _cracks} and {@code _glowmask} beside it) at its
 * own scale ({@link WildParts}), and a broken zone hides by {@link BossWear}. The models and skins are stand-ins
 * ({@code tools/textures/wild_fauna.py}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildClient {
    private WildClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WildFauna.WALL_SKINK.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>("wall_skink"), 0.4F));
        event.registerEntityRenderer(WildFauna.CANYON_LEAPER.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>("wall_skink"), 0.45F)
                .withScale(WildParts.LEAPER_SCALE));
        event.registerEntityRenderer(WildFauna.GLOOM_SKINK.get(), c -> new BossGeoRenderer<>(c, new Model<SkinkEntity>("wall_skink"), 0.6F)
                .withScale(WildParts.GLOOM_SCALE));
        event.registerEntityRenderer(WildFauna.ROOTLING.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>("rootling"), 0.3F));
        event.registerEntityRenderer(WildFauna.ROOTLING_MENDER.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>("rootling"), 0.3F));
        event.registerEntityRenderer(WildFauna.STUMP_BRUTE.get(), c -> new BossGeoRenderer<>(c, new Model<RootlingEntity>("rootling"), 0.6F)
                .withScale(WildParts.BRUTE_SCALE));
        event.registerEntityRenderer(WildFauna.THORNBACK.get(), c -> new BossGeoRenderer<>(c, new Model<ThornbackEntity>("thornback"), 0.45F));
        event.registerEntityRenderer(WildFauna.QUILLCASTER.get(), c -> new BossGeoRenderer<>(c, new Model<ThornbackEntity>("thornback"), 0.5F)
                .withScale(WildParts.QUILLCASTER_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_GRUB.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>("stonewasp"), 0.2F)
                .withScale(WildParts.GRUB_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_WARDER.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>("stonewasp"), 0.7F)
                .withScale(WildParts.WARDER_SCALE));
        event.registerEntityRenderer(WildFauna.STONEWASP_SPITTER.get(), c -> new BossGeoRenderer<>(c, new Model<StonewaspEntity>("stonewasp"), 0.5F));
        event.registerEntityRenderer(WildFauna.ASHPICKER.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>("ash_kite"), 0.2F)
                .withScale(WildParts.ASHPICKER_SCALE));
        event.registerEntityRenderer(WildFauna.PYRE_KITE.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>("ash_kite"), 0.4F));
        event.registerEntityRenderer(WildFauna.BONEBREAKER.get(), c -> new BossGeoRenderer<>(c, new Model<KiteEntity>("ash_kite"), 0.6F)
                .withScale(WildParts.BONEBREAKER_SCALE));
    }

    /** A family's model and clips, the form's own skin. */
    private static final class Model<T extends WildBeast> extends DefaultedEntityGeoModel<T> {
        Model(String family) {
            super(ExileFrontier.id(family));
        }

        @Override
        public ResourceLocation getTextureResource(T beast) {
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType());
            return type.withPath(p -> "textures/entity/" + p + ".png");
        }

        @Override
        public void setCustomAnimations(T beast, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(beast, instanceId, state);
            BossWear.apply(this, beast.parts());
        }
    }
}
