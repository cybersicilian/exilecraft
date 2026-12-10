package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.moon.DrifterEntity;
import com.cybersicilian.exile_frontier.moon.LurkerEntity;
import com.cybersicilian.exile_frontier.moon.MoonBeast;
import com.cybersicilian.exile_frontier.moon.MoonFauna;
import com.cybersicilian.exile_frontier.moon.RamEntity;
import com.cybersicilian.exile_frontier.moon.SkipperEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Moon fauna's renderers (#2654), kept beside {@link FrontierClient} rather than in it: each family shares one
 * model and its clips ({@code regolith_skipper}, {@code moon_ram}), and each form wears its own skin
 * ({@code textures/entity/<form>.png}, with its {@code _cracks} and {@code _glowmask} beside it). Broken horns or legs
 * hide by {@link BossWear}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MoonClient {
    private MoonClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MoonFauna.DUSTSKIPPER.get(), c -> new BossGeoRenderer<>(c, new Model<SkipperEntity>("regolith_skipper"), 0.4F));
        event.registerEntityRenderer(MoonFauna.SHARDSKIPPER.get(), c -> new BossGeoRenderer<>(c, new Model<SkipperEntity>("regolith_skipper"), 0.45F));
        event.registerEntityRenderer(MoonFauna.MOONRAM.get(), c -> new BossGeoRenderer<>(c, new Model<RamEntity>("moon_ram"), 0.6F));
        event.registerEntityRenderer(MoonFauna.RINGHORN.get(), c -> new BossGeoRenderer<>(c, new Model<RamEntity>("moon_ram"), 0.8F)
                .withScale(com.cybersicilian.exile_frontier.moon.MoonParts.RINGHORN_SCALE));
        event.registerEntityRenderer(MoonFauna.AIRLEECH.get(), c -> new BossGeoRenderer<>(c, new Model<DrifterEntity>("vacuum_drifter"), 0.0F)
                .withScale(com.cybersicilian.exile_frontier.moon.MoonParts.AIRLEECH_SCALE));
        event.registerEntityRenderer(MoonFauna.TIDEWRAITH.get(), c -> new BossGeoRenderer<>(c, new Model<DrifterEntity>("vacuum_drifter"), 0.0F));
        event.registerEntityRenderer(MoonFauna.MARE_LURKER.get(), c -> new BossGeoRenderer<>(c, new Model<LurkerEntity>("mare_lurker"), 0.9F));
        event.registerEntityRenderer(MoonFauna.SURVEYOR.get(), SurveyorRenderer::new); // from blocks until modelled (#1164)
    }

    /** A family's model and clips, the form's own skin. */
    private static final class Model<T extends MoonBeast> extends DefaultedEntityGeoModel<T> {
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
