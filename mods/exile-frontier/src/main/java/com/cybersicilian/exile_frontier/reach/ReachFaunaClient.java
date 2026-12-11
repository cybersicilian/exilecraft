package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.client.renderer.entity.BeeRenderer;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.BreezeRenderer;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.renderer.entity.MagmaCubeRenderer;
import net.minecraft.client.renderer.entity.PillagerRenderer;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.StrayRenderer;
import net.minecraft.client.renderer.entity.StriderRenderer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.VindicatorRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client entity renderers for Reach fauna reusing vanilla rigs (#3299, #3300, #3301, #3302). */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ReachFaunaClient {
    private ReachFaunaClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ReachFauna.COIL_GRAZER.get(), SheepRenderer::new);
        e.registerEntityRenderer(ReachFauna.ARC_STALKER.get(), BreezeRenderer::new);
        e.registerEntityRenderer(ReachFauna.SPIRE_RAIDER.get(), BlazeRenderer::new);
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
}
