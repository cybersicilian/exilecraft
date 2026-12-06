package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Rhev Boul's look, for now: the wandering trader's model shrunk to gremlin size. Art need (#see docs/emporium.md):
 * his own model (GeckoLib, big ears, long nose, a waistcoat of pockets) and skin, drawn to the pack's 3D-model rules.
 */
final class EmporiumClient {
    private EmporiumClient() {}

    private static final ResourceLocation PLACEHOLDER =
            ResourceLocation.withDefaultNamespace("textures/entity/wandering_trader.png");

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(EmporiumInit.RHEV_BOUL.get(), RhevRenderer::new));
    }

    static final class RhevRenderer extends MobRenderer<RhevBoulEntity, VillagerModel<RhevBoulEntity>> {
        RhevRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new VillagerModel<>(ctx.bakeLayer(ModelLayers.WANDERING_TRADER)), 0.3F);
        }

        @Override
        protected void scale(RhevBoulEntity rhev, PoseStack pose, float partial) {
            pose.scale(0.5F, 0.5F, 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(RhevBoulEntity rhev) {
            return PLACEHOLDER;
        }
    }
}
