package com.cybersicilian.exile_frontier.ampeel;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.client.model.SquidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client renderer for {@link AmpEelEntity} reusing the vanilla luminescent squid rig (#3377). */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AmpEelClient {
    private AmpEelClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(AmpEels.AMP_EEL.get(), AmpEelRenderer::new);
    }

    static final class AmpEelRenderer extends MobRenderer<AmpEelEntity, SquidModel<AmpEelEntity>> {
        private static final ResourceLocation TEXTURE =
                ResourceLocation.withDefaultNamespace("textures/entity/squid/glow_squid.png");

        AmpEelRenderer(EntityRendererProvider.Context context) {
            super(context, new SquidModel<>(context.bakeLayer(ModelLayers.GLOW_SQUID)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(AmpEelEntity entity) {
            return TEXTURE;
        }
    }
}
