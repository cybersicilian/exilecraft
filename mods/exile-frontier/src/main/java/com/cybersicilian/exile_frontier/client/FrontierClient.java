package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FrontierClient {
    private FrontierClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FrontierRegistries.TOLLING_RING.get(), BellRingRenderer::ring);
        event.registerEntityRenderer(FrontierRegistries.TOLLING_BELL.get(), BellRingRenderer::single);
        event.registerEntityRenderer(FrontierRegistries.FOUNDRY_KEEPER.get(), FoundryKeeperRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.CAST_COPY.get(), c -> new ThrownItemRenderer<>(c, 1.25F, true));
        event.registerEntityRenderer(FrontierRegistries.SLAG_REGENT.get(), SlagRegentRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.MOLTEN_GLOB.get(), c -> new ThrownItemRenderer<>(c, 1.5F, true));
        event.registerEntityRenderer(FrontierRegistries.GALE_ORRERY.get(), OrreryRenderer::orrery);
        event.registerEntityRenderer(FrontierRegistries.ORRERY_PLANET.get(), OrreryRenderer::planet);
        event.registerBlockEntityRenderer(FrontierRegistries.CRYOPOD_ENTITY.get(), CryopodRenderer::new);
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(CryopodRenderer.DOOR);
    }
}
