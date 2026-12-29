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

    private static final ModelLayerLocation GOLEM =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("exile_legends", "meatboy"), "main");

    private static final class MeatboyRenderer extends MobRenderer<Meatboy, MeatboyModel> {
        private static final ResourceLocation APRON =
                ResourceLocation.fromNamespaceAndPath("exile_legends","textures/entity/meatboy.png");
        MeatboyRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new MeatboyModel(ctx.bakeLayer(GOLEM)), .55F);
        }
        @Override public ResourceLocation getTextureLocation(Meatboy tech) { return APRON; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(GOLEM, MeatboyModel::layer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(EmporiumInit.MEATBOY.get(), MeatboyRenderer::new));
        BoulMarket.receive = BoulScreen::receive;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> BoulScreen.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EmporiumInterior::render);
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
