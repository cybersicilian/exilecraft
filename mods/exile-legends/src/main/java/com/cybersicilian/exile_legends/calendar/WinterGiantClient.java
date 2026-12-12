package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Placeholder renderer for the Winter Giant (#3381): reuses the humanoid frame scaled through {@code Attributes.SCALE}
 * until bespoke giant art is painted.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WinterGiantClient {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");

    private WinterGiantClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WinterGiants.WINTER_GIANT.get(), WinterGiantRenderer::new);
    }

    static final class WinterGiantRenderer extends HumanoidMobRenderer<WinterGiantEntity, HumanoidModel<WinterGiantEntity>> {
        WinterGiantRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 1.2F);
        }

        @Override
        public ResourceLocation getTextureLocation(WinterGiantEntity entity) {
            return TEXTURE;
        }
    }
}
