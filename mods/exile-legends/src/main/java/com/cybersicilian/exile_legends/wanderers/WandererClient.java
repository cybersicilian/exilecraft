package com.cybersicilian.exile_legends.wanderers;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Placeholder look for every wanderer: the spider model, sized by the scale attribute, with the spider or cave spider
 * texture by material. Art need: a model per body plan (crawler, strider, coiled, many-legged) and a texture per
 * material (basalt, verdigris, glass, bone, slag).
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WandererClient {
    private WandererClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WanderersInit.WANDERER.get(), WandererRenderer::new);
    }

    static final class WandererRenderer extends MobRenderer<WandererEntity, SpiderModel<WandererEntity>> {
        private static final ResourceLocation SPIDER = ResourceLocation.withDefaultNamespace("textures/entity/spider/spider.png");
        private static final ResourceLocation CAVE_SPIDER = ResourceLocation.withDefaultNamespace("textures/entity/spider/cave_spider.png");

        WandererRenderer(EntityRendererProvider.Context context) {
            super(context, new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER)), 1.0F);
        }

        @Override
        public ResourceLocation getTextureLocation(WandererEntity entity) {
            return "cave_spider".equals(entity.texture()) ? CAVE_SPIDER : SPIDER;
        }
    }
}
