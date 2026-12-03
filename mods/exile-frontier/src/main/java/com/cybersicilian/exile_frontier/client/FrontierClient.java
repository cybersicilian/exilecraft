package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.CaretakerModel;
import com.cybersicilian.exile_frontier.client.model.FoundryKeeperModel;
import com.cybersicilian.exile_frontier.client.model.GaleOrreryGeoModel;
import com.cybersicilian.exile_frontier.client.model.LooseStormGeoModel;
import com.cybersicilian.exile_frontier.client.model.OrreryPlanetGeoModel;
import com.cybersicilian.exile_frontier.client.model.SlagRegentGeoModel;
import com.cybersicilian.exile_frontier.client.model.TollingBellModel;
import com.cybersicilian.exile_frontier.client.model.TollingRingModel;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.client.renderer.entity.NoopRenderer;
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
        event.registerEntityRenderer(FrontierRegistries.TOLLING_RING.get(), TollingRingRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.TOLLING_BELL.get(), TollingBellRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.FOUNDRY_KEEPER.get(), FoundryKeeperRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.CAST_COPY.get(), c -> new ThrownItemRenderer<>(c, 1.25F, true));
        event.registerEntityRenderer(FrontierRegistries.SLAG_REGENT.get(), c -> new BossGeoRenderer<>(c, new SlagRegentGeoModel(), 1.2F));
        event.registerEntityRenderer(FrontierRegistries.MOLTEN_GLOB.get(), c -> new ThrownItemRenderer<>(c, 1.5F, true));
        event.registerEntityRenderer(FrontierRegistries.GALE_ORRERY.get(), c -> new BossGeoRenderer<>(c, new GaleOrreryGeoModel(), 0.0F));
        event.registerEntityRenderer(FrontierRegistries.ORRERY_PLANET.get(), c -> new BossGeoRenderer<>(c, new OrreryPlanetGeoModel(), 0.3F));
        event.registerEntityRenderer(FrontierRegistries.LOOSE_STORM.get(), c -> new BossGeoRenderer<>(c, new LooseStormGeoModel(), 0.0F));
        // A boss's part hitboxes are seen through the boss's own model; they draw nothing themselves.
        event.registerEntityRenderer(FrontierRegistries.BOSS_PART.get(), NoopRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.CARETAKER.get(), CaretakerRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.CRYOPOD_ENTITY.get(), CryopodRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.SPECIMEN_GLASS_ENTITY.get(), SpecimenGlassRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.RECKONING_BOARD_ENTITY.get(), ReckoningBoardRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.WORKS_ENTITY.get(), FoundryWorksClient::renderer);
    }

    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        com.cybersicilian.exile_frontier.wake.ReckoningBoardBlock.openScreen =
                board -> net.minecraft.client.Minecraft.getInstance().setScreen(new ReckoningBoardScreen(board));
        com.cybersicilian.exile_core.sky.client.ClientSky.hold(SandsTwilight.HOLD);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(TollingRingModel.LAYER, TollingRingModel::createBodyLayer);
        event.registerLayerDefinition(TollingBellModel.LAYER, TollingBellModel::createBodyLayer);
        event.registerLayerDefinition(FoundryKeeperModel.LAYER, FoundryKeeperModel::createBodyLayer);
        event.registerLayerDefinition(CaretakerModel.LAYER, CaretakerModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.cybersicilian.exile_frontier.ziggurat.ZigguratRegistry.GLINT.get(), GlintParticle.Provider::new);
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(CryopodRenderer.DOOR);
        FoundryWorksClient.models(event::register);
    }
}
