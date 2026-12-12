package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.client.model.SilverfishModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.BeeRenderer;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.BreezeRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.renderer.entity.MagmaCubeRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.PillagerRenderer;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.StrayRenderer;
import net.minecraft.client.renderer.entity.StriderRenderer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.VindicatorRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client entity renderers for Reach fauna reusing vanilla rigs (#3299, #2654, #3300, #3301, #3302). */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ReachFaunaClient {
    private ReachFaunaClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ReachFauna.COIL_GRAZER.get(), SheepRenderer::new);
        e.registerEntityRenderer(ReachFauna.ARC_STALKER.get(), BreezeRenderer::new);
        e.registerEntityRenderer(ReachFauna.SPIRE_RAIDER.get(), BlazeRenderer::new);
        e.registerEntityRenderer(ReachFauna.SPARKCUR.get(), SparkcurRenderer::new);
        e.registerEntityRenderer(ReachFauna.STORMHOUND.get(), StormhoundRenderer::new);
        e.registerEntityRenderer(ReachFauna.COILGNAW.get(), CoilgnawRenderer::new);
        e.registerEntityRenderer(ReachFauna.PRISM_GRAZER.get(), GoatRenderer::new);
        e.registerEntityRenderer(ReachFauna.GLINT_HUNTER.get(), StrayRenderer::new);
        e.registerEntityRenderer(ReachFauna.MIRROR_RAIDER.get(), VexRenderer::new);
        e.registerEntityRenderer(ReachFauna.SLAGSHELL.get(), StriderRenderer::new);
        e.registerEntityRenderer(ReachFauna.KILN_STALKER.get(), MagmaCubeRenderer::new);
        e.registerEntityRenderer(ReachFauna.SLAG_RAIDER.get(), WitherSkeletonRenderer::new);
        e.registerEntityRenderer(ReachFauna.BRASS_DRONE.get(), BeeRenderer::new);
        e.registerEntityRenderer(ReachFauna.PENDULUM_STALKER.get(), VindicatorRenderer::new);
        e.registerEntityRenderer(ReachFauna.GEAR_RAIDER.get(), PillagerRenderer::new);
    }

    static final class SparkcurRenderer extends MobRenderer<ReachFauna.Sparkcur, SpiderModel<ReachFauna.Sparkcur>> {
        private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/spider/cave_spider.png");

        SparkcurRenderer(EntityRendererProvider.Context context) {
            super(context, new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER)), 0.45F);
        }

        @Override
        public ResourceLocation getTextureLocation(ReachFauna.Sparkcur entity) {
            return TEXTURE;
        }
    }

    static final class StormhoundRenderer extends MobRenderer<ReachFauna.Stormhound, SpiderModel<ReachFauna.Stormhound>> {
        private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/spider/spider.png");

        StormhoundRenderer(EntityRendererProvider.Context context) {
            super(context, new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER)), 0.55F);
        }

        @Override
        public ResourceLocation getTextureLocation(ReachFauna.Stormhound entity) {
            return TEXTURE;
        }
    }

    static final class CoilgnawRenderer extends MobRenderer<ReachFauna.Coilgnaw, SilverfishModel<ReachFauna.Coilgnaw>> {
        private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/silverfish.png");

        CoilgnawRenderer(EntityRendererProvider.Context context) {
            super(context, new SilverfishModel<>(context.bakeLayer(ModelLayers.SILVERFISH)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(ReachFauna.Coilgnaw entity) {
            return TEXTURE;
        }
    }
}
