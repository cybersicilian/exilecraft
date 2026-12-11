package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Exile: SCP's renderers and model layers. */
@EventBusSubscriber(modid = ExileScp.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ScpClient {
    private ScpClient() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CarbuncleModel.LAYER, CarbuncleModel::createLayer);
        event.registerLayerDefinition(ComposerModel.LAYER, ComposerModel::createLayer);
        event.registerLayerDefinition(PestModel.LAYER, PestModel::createLayer);
        event.registerLayerDefinition(GemCrabModel.LAYER, GemCrabModel::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ScpRegistry.CARBUNCLE.get(), CarbuncleRenderer::new);
        event.registerEntityRenderer(ScpRegistry.COMPOSER.get(), ComposerRenderer::new);
        event.registerEntityRenderer(ScpRegistry.PEST.get(), PestRenderer::new);
        event.registerEntityRenderer(ScpRegistry.POWER_LEECH.get(), PowerLeechRenderer::new);
        event.registerEntityRenderer(ScpRegistry.GEM_CRAB.get(), GemCrabRenderer::new);
        event.registerEntityRenderer(ScpRegistry.STALKER.get(), StalkerRenderer::new);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> SpecimenTextures.clear());
    }
}
