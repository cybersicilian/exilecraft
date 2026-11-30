package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.FairyEntity;
import com.cybersicilian.terramity.entity.PortEntities;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Client wiring: entity renderers. */
@EventBusSubscriber(modid = Terramity.MOD_ID, value = Dist.CLIENT)
public final class PortClient {
    private PortClient() {
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        PortEntities.FAIRIES.forEach(type -> event.registerEntityRenderer(type.get(), FairyRenderer::new));
    }

    /** Terramity draws fairies translucent, with a full-bright glow texture over them. */
    static final class FairyRenderer extends GeoEntityRenderer<FairyEntity> {
        FairyRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context) {
            super(context, new PortGeoModel<>("bluefairy", "bluefairy", f -> "fairy" + f.colour().name()));
            addRenderLayer(new GlowLayer<>(this, f -> "fairy" + f.colour().name() + "glow"));
            shadowRadius = 0.2F;
        }

        @Override
        public RenderType getRenderType(FairyEntity fairy, ResourceLocation texture,
                                        net.minecraft.client.renderer.MultiBufferSource buffers, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }
    }
}
