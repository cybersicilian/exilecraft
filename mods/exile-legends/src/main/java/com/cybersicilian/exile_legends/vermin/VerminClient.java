package com.cybersicilian.exile_legends.vermin;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.client.model.SilverfishModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The rat's fallback look, the silverfish model and texture: Exile Core's remodel ({@code remodel/Remodel.ALL}) draws it
 * with the pack's rat model in its black coat over this, wherever GeckoLib and the model are in the jar.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VerminClient {
    private VerminClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VerminInit.RAT.get(), RatRenderer::new);
    }

    static final class RatRenderer extends MobRenderer<RatEntity, SilverfishModel<RatEntity>> {
        private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/silverfish.png");

        RatRenderer(EntityRendererProvider.Context context) {
            super(context, new SilverfishModel<>(context.bakeLayer(ModelLayers.SILVERFISH)), 0.25F);
        }

        @Override
        public ResourceLocation getTextureLocation(RatEntity entity) {
            return TEXTURE;
        }
    }
}
