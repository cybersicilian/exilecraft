package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.block.WoodSet;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import net.minecraft.client.renderer.Sheets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.gui.map.RegisterMapDecorationRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Redwood needles keep one deep evergreen tint everywhere, like spruce, rather than the biome's foliage colour. */
@EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildClient {
    static final int NEEDLES = 0x4F7A45;
    /** The windspar's needles: blue-grey, frosted by the high wind (#3393). */
    static final int WIND_NEEDLES = 0x6E8A86;

    private WildClient() {
    }

    /** The sign atlas needs to know every wood type before it builds its materials. */
    @SubscribeEvent
    static void clientSetup(FMLClientSetupEvent event) {
        CompassScreen.initEvents();
        event.enqueueWork(() -> WoodSet.all().forEach(w -> Sheets.addWoodType(w.type)));
        event.enqueueWork(() -> com.cybersicilian.exile_core.map.MapLayers.register(new SurveyReadingLayer())); // #1790
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            PlaceSync.clear();
            FantasySheets.clear();
            FantasyOverlays.clear();
            com.cybersicilian.exile_wilderness.world.gazetteer.RegionReport.clear();
        });
    }

    /** The compass bar and location tag at the top of the screen; the atlas's minimap at the bottom right. */
    @SubscribeEvent
    static void guiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, CompassBar.LAYER, CompassBar::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, Minimap.LAYER, Minimap::render);
    }

    /** Other mods' tint layers for the minimap (MinimapTints, #1329). */
    @SubscribeEvent
    static void imc(InterModProcessEvent event) {
        MinimapTints.onImc(event);
    }

    /** Place names on maps, lettered in their own styles. */
    @SubscribeEvent
    static void mapLabels(RegisterMapDecorationRenderersEvent event) {
        MapLabels.register(event);
    }

    /** Running water's foam, spray, bubbles and drifting leaves and twigs. */
    @SubscribeEvent
    static void particles(RegisterParticleProvidersEvent event) {
        com.cybersicilian.exile_wilderness.client.stream.StreamParticles.register(event);
    }

    /** The Foxfire Hollows' glowworm. */
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.GLOWWORM.get(), GlowwormRenderer::new);
        com.cybersicilian.exile_wilderness.entity.WildEntities.BIRDS.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), ctx -> new WildBirdRenderer(ctx, kind)));
        com.cybersicilian.exile_wilderness.entity.WildEntities.INSECTS.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), ctx -> new WildInsectRenderer(ctx, kind)));
        com.cybersicilian.exile_wilderness.entity.WildEntities.SALAMANDERS.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), ctx -> new SalamanderRenderer(ctx, kind)));
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.TREE_FROG.get(), TreeFrogRenderer::new);
        com.cybersicilian.exile_wilderness.entity.WildEntities.SEA_CREATURES.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), ctx -> new com.cybersicilian.exile_wilderness.client.sea.SeaCreatureRenderer(ctx, kind))); // first drafts (#3624)
        com.cybersicilian.exile_wilderness.entity.WildEntities.SKY_CRITTERS.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), ctx -> new SkyCritterRenderer(ctx, kind))); // placeholder look (#2703)
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.CRYSTALBACK.get(), CrystalbackRenderer::new); // placeholder look (#1514)
        event.registerBlockEntityRenderer(com.cybersicilian.exile_wilderness.block.cavern.CavernFurniture.PEDESTAL_ENTITY.get(), CavernPedestalRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.CAVERN_SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.LARVIKITE_ELEMENTAL.get(), com.cybersicilian.exile_wilderness.client.cavern.LarvikiteElementalRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.LARVIKITE_GOLEM.get(), com.cybersicilian.exile_wilderness.client.cavern.LarvikiteGolemRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.HOPLITE.get(), com.cybersicilian.exile_wilderness.client.cavern.HopliteRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.THROWN_JAVELIN.get(), com.cybersicilian.exile_wilderness.client.cavern.ThrownJavelinRenderer::new);
        event.registerEntityRenderer(com.cybersicilian.exile_wilderness.entity.WildEntities.GORGON.get(), com.cybersicilian.exile_wilderness.client.cavern.GorgonRenderer::new);
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GlowwormRenderer.LAYER, GlowwormRenderer.Model::createBodyLayer);
        WildBirdRenderer.LAYERS.forEach((build, layer) -> event.registerLayerDefinition(layer, () -> WildBirdModel.layer(build)));
        WildInsectRenderer.LAYERS.forEach((kind, layer) -> event.registerLayerDefinition(layer, () -> WildInsectRenderer.Model.layer(kind)));
        event.registerLayerDefinition(SalamanderRenderer.LAYER, SalamanderRenderer.Model::layer);
        com.cybersicilian.exile_wilderness.client.sea.SeaCreatureRenderer.LAYERS.forEach((kind, layer) ->
                event.registerLayerDefinition(layer, () -> com.cybersicilian.exile_wilderness.client.sea.SeaShapes.layer(kind.id())));
        SkyCritterRenderer.LAYERS.forEach((kind, layer) -> event.registerLayerDefinition(layer, () -> SkyCritterRenderer.Model.layer(kind)));
        event.registerLayerDefinition(CrystalbackRenderer.LAYER, CrystalbackRenderer.Model::layer);
        event.registerLayerDefinition(com.cybersicilian.exile_wilderness.client.cavern.LarvikiteElementalRenderer.LAYER, com.cybersicilian.exile_wilderness.client.cavern.LarvikiteElementalRenderer.Model::layer);
        event.registerLayerDefinition(com.cybersicilian.exile_wilderness.client.cavern.LarvikiteGolemRenderer.LAYER, com.cybersicilian.exile_wilderness.client.cavern.LarvikiteGolemRenderer.Model::layer);
        event.registerLayerDefinition(com.cybersicilian.exile_wilderness.client.cavern.HopliteRenderer.LAYER, com.cybersicilian.exile_wilderness.client.cavern.HopliteRenderer.Model::layer);
        event.registerLayerDefinition(com.cybersicilian.exile_wilderness.client.cavern.ThrownJavelinRenderer.LAYER, com.cybersicilian.exile_wilderness.client.cavern.ThrownJavelinRenderer::layer);
        event.registerLayerDefinition(com.cybersicilian.exile_wilderness.client.cavern.GorgonRenderer.LAYER, com.cybersicilian.exile_wilderness.client.cavern.GorgonRenderer.Model::layer);
    }

    @SubscribeEvent
    static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> NEEDLES, WildBlocks.REDWOOD_LEAVES.get());
        event.register((state, level, pos, tint) -> WIND_NEEDLES, WildBlocks.WINDSPAR_LEAVES.get());
    }

    @SubscribeEvent
    static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> NEEDLES, WildBlocks.REDWOOD_LEAVES.get());
        event.register((stack, tint) -> WIND_NEEDLES, WildBlocks.WINDSPAR_LEAVES.get());
    }
}
