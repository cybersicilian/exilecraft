package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Travelers' looks: the wandering trader's model and skin until the pack has its own peddler. */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RoadsClient {
    private RoadsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RoadsInit.PEDDLER.get(), TravelerRenderer::new);
        event.registerEntityRenderer(RoadsInit.WAYFARER.get(), TravelerRenderer::new);
    }

    static final class TravelerRenderer extends MobRenderer<TravelerEntity, VillagerModel<TravelerEntity>> {
        private static final ResourceLocation SKIN = ResourceLocation.withDefaultNamespace("textures/entity/wandering_trader.png");

        TravelerRenderer(EntityRendererProvider.Context context) {
            super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.WANDERING_TRADER)), 0.5F);
            addLayer(new CrossedArmsItemLayer<>(this, context.getItemInHandRenderer()));
        }

        @Override
        public ResourceLocation getTextureLocation(TravelerEntity entity) {
            return SKIN;
        }
    }
}
