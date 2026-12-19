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
 * Look of every wanderer: the spider model, sized by the scale attribute, in the material's own skin
 * (textures/entity/wanderer/, drawn by tools/textures/wanderers.py). Art still owed: a model per body plan (crawler,
 * strider, coiled, many-legged); the skins share the spider's box UV until then.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WandererClient {
    private WandererClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WanderersInit.WANDERER.get(), WandererRenderer::new);
    }

    static final class WandererRenderer extends MobRenderer<WandererEntity, SpiderModel<WandererEntity>> {
        private static final String SKINS = "textures/entity/wanderer/%s.png";

        WandererRenderer(EntityRendererProvider.Context context) {
            super(context, new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER)), 1.0F);
        }

        /** Worlds made before the skins named "spider" or "cave_spider": they get the basalt skin. */
        private static String skin(String texture) {
            return switch (texture) {
                case "basalt", "verdigris", "glass", "bone", "slag" -> texture;
                default -> "basalt";
            };
        }

        @Override
        public ResourceLocation getTextureLocation(WandererEntity entity) {
            return ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, SKINS.formatted(skin(entity.texture())));
        }
    }
}
