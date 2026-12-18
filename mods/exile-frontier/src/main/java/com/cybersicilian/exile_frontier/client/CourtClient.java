package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.lichlord.CourtPrisoner;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry;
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
 * The Fortress of Solitude's client side: a freed prisoner. A stand-in: a plain humanoid in the default skin until the
 * pack's folk renderer dresses them (docs/places/fortress-of-solitude.md § Open).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CourtClient {
    private CourtClient() {
    }

    private static final ResourceLocation PRISONER = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LichLordRegistry.COURT_PRISONER.get(), PrisonerRenderer::new);
    }

    private static final class PrisonerRenderer extends HumanoidMobRenderer<CourtPrisoner, HumanoidModel<CourtPrisoner>> {
        PrisonerRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(CourtPrisoner prisoner) {
            return PRISONER;
        }
    }
}
