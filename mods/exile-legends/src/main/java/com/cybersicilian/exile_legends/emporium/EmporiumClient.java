package com.cybersicilian.exile_legends.emporium;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Rhev Boul's look: his own model ({@link RhevModel}) and skin, at full size (a block tall). */
final class EmporiumClient {
    private EmporiumClient() {}

    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("exile_legends", "rhev_boul"), "main");
    private static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath("exile_legends", "textures/entity/rhev_boul.png");

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(LAYER, RhevModel::layer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(EmporiumInit.RHEV_BOUL.get(), RhevRenderer::new));
    }

    static final class RhevRenderer extends MobRenderer<RhevBoulEntity, RhevModel> {
        RhevRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new RhevModel(ctx.bakeLayer(LAYER)), 0.3F);
        }

        @Override
        public ResourceLocation getTextureLocation(RhevBoulEntity rhev) {
            return SKIN;
        }
    }
}
