package com.cybersicilian.exile_wilderness;

import com.cybersicilian.exile_wilderness.block.WakeBlocks;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.block.WildOres;
import com.cybersicilian.exile_wilderness.world.WildFeatures;
import com.cybersicilian.exile_wilderness.world.landmark.Charting;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkCommands;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.cybersicilian.exile_wilderness.world.landmark.Landmarks;
import com.cybersicilian.exile_wilderness.world.atlas.Atlases;
import com.cybersicilian.exile_wilderness.world.places.Discoveries;
import com.cybersicilian.exile_wilderness.world.places.PlaceCommands;
import com.cybersicilian.exile_wilderness.world.places.PlaceDiscovery;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.rings.WildBiomeSources;
import net.neoforged.neoforge.common.NeoForge;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/**
 * Exile Wilderness: the world generation thread's content (docs/worldgen.md). First: the redwood grove and its
 * giant redwoods, from 1x1 young trees to 7x7 hollow elders, grown from squares of saplings up to 7x7.
 */
@Mod(ExileWilderness.MODID)
public final class ExileWilderness {
    public static final String MODID = "exile_wilderness";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileWilderness(IEventBus modBus, ModContainer container) {
        com.cybersicilian.exile_core.world.gen.WayworksRelief.install(com.cybersicilian.exile_wilderness.world.wayworks.ReliefLand::of);
        com.cybersicilian.exile_wilderness.world.weather.BiomeLightning.register(container);
        com.cybersicilian.exile_wilderness.world.wayworks.far.FarSource.register(container); // DH far terrain (#3451)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.far.FarCheck::register); // /exile_wilderness far check
        // Trapdoor railings, fence-post tables and the like in every structure become real decor (Ian, 2026-12-02).
        com.cybersicilian.exile_wilderness.world.motif.StructureMotifs.register(container);
        // Other mods' monotone masonry ruins weather as they are placed (#3434).
        com.cybersicilian.exile_wilderness.world.motif.Weathering.register();
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.weather.BiomeLightning::onPlayerTick);
        com.cybersicilian.exile_wilderness.fathom.WarrenFinds.bootstrap(); // Warren salvage (#3685)
        WakeBlocks.bootstrap();
        com.cybersicilian.exile_wilderness.block.RingBlocks.bootstrap(); // the ring biomes' blocks: peat (#1708)
        com.cybersicilian.exile_wilderness.block.SeaBlocks.bootstrap(); // the sea and coast biomes' blocks (#1667)
        com.cybersicilian.exile_wilderness.block.sea.SeaFarmBlocks.bootstrap(); // sea farming and the tide (docs/oceans.md wave 2)
        com.cybersicilian.exile_wilderness.block.hold.HoldBlocks.bootstrap(); // Fathom living shell and lamps (#3674)
        com.cybersicilian.exile_wilderness.block.PaletteStones.bootstrap(); // Create palette stones' missing looks (#2932)
        com.cybersicilian.exile_wilderness.block.CavernStones.bootstrap(); // Larvikite Caverns and Marble Galleries stones
        com.cybersicilian.exile_wilderness.block.PeriodGlass.bootstrap(); // crude and crystal glass
        com.cybersicilian.exile_wilderness.block.HollowBlocks.bootstrap();
        com.cybersicilian.exile_wilderness.block.DyePlants.bootstrap(); // the rare dye plants and cochineal (#1536, #1533)
        com.cybersicilian.exile_wilderness.block.sky.SkyBlocks.bootstrap(); // what grows on the floating islands (docs/sky-life.md)
        // Woodland mushrooms: flushes, spore prints and truffle pigs (#1776).
        com.cybersicilian.exile_wilderness.block.mushroom.WildMushrooms.bootstrap();
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.block.mushroom.SporePaperBlock::onUse);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.block.mushroom.TruffleHunters::onTick);
        com.cybersicilian.exile_wilderness.block.reef.ReefBlocks.bootstrap(); // the barrier reef (#1782)
        com.cybersicilian.exile_wilderness.block.garden.WildGardens.bootstrap(); // wild gardens to forage (#2494)
        com.cybersicilian.exile_wilderness.block.orchard.OrchardBlocks.bootstrap(); // HC2 trees' own leaves, trellis vines (#2521)
        WildOres.bootstrap();
        com.cybersicilian.exile_wilderness.block.SeamBlocks.bootstrap(); // the globe's layer seams (#1574)
        com.cybersicilian.exile_wilderness.block.cavern.CavernFurniture.register(modBus);
        com.cybersicilian.exile_wilderness.block.sky.StarheathBlockEntity.register(modBus);
        WildBlocks.BLOCKS.register(modBus);
        WildBlocks.ITEMS.register(modBus);
        com.cybersicilian.exile_wilderness.block.trap.Traps.register(modBus); // structure traps of pack parts (#1878)
        com.cybersicilian.exile_wilderness.entity.WildEntities.register(modBus);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.entity.cavern.Gorgon::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.entity.WildChorus::onPlayerTick); // birdsong at the local dawn (#1777)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.entity.CagedCrickets::onPlayerTick); // a caged cricket reads the air (#1778)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.entity.CagedCrickets::onLogout);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.entity.FrogCalls::onPlayerTick); // frogs call before a storm (#1779)
        com.cybersicilian.exile_wilderness.particle.WildParticles.register(modBus); // running water's foam, spray, bubbles and drift
        WildFeatures.FEATURES.register(modBus);
        WildFeatures.PLACEMENTS.register(modBus);
        // Switches off a kept mod's own worldgen by namespace: HarvestCraft 2's gardens and trees (#2494).
        com.cybersicilian.exile_wilderness.world.RemoveNamespaceFeatures.register(modBus);
        com.cybersicilian.exile_wilderness.world.drainage.Drainage.register(modBus); // streams, lakes and their way to the sea
        com.cybersicilian.exile_wilderness.world.landform.LandformSite.register(modBus); // named landform sites (#1038)
        WildBiomeSources.SOURCES.register(modBus);
        // Structure loot rolls by the ring its chest stands in (tools/progression/structure_loot.py).
        com.cybersicilian.exile_wilderness.world.rings.InRing.register(modBus);
        // Ring holds refuse starts through Exile Core's one structure veto (generation, /locate, the world map: #1683).
        com.cybersicilian.exile_core.world.structure.StructureVetoes.register(
                com.cybersicilian.exile_wilderness.world.rings.RingStructures::refuses);
        // and one shared spacing between structure sets (#3561).
        com.cybersicilian.exile_core.world.structure.StructureVetoes.register(
                com.cybersicilian.exile_wilderness.world.rings.StructureSpacing::refuses);
        Landmarks.register(modBus);
        com.cybersicilian.exile_wilderness.world.capital.Capitals.register(modBus);
        com.cybersicilian.exile_wilderness.world.capital.CapitalBuildings.init(); // its buildings, for the location tag
        // Template sites: model-made structure templates placed whole (docs/structures-from-models.md, #2262).
        com.cybersicilian.exile_wilderness.world.site.TemplateSites.register(modBus);
        // The Core's heart: the Hearth cavern carved by the hollow density function, and Kaplan's Keep in it (#1943).
        com.cybersicilian.exile_wilderness.world.noise.Hollow.register(modBus);
        com.cybersicilian.exile_wilderness.world.keep.KaplansKeep.register(modBus);
        // The Stellar Cannon's muzzle at the south pole and the Vigil round it (docs/stellar-cannon.md, #1576).
        com.cybersicilian.exile_wilderness.world.cannon.StellarCannon.register(modBus);
        // The two wonders, one of each per world: the Mines of Thanok (#2267) and Olsyippius (#2265).
        com.cybersicilian.exile_wilderness.world.wonder.Wonders.register(modBus);
        // Floating islands: minor ones in the overworld's sky, major ones in the Welkin (docs/welkin.md).
        com.cybersicilian.exile_wilderness.world.island.SkyIslands.register(modBus);
        com.cybersicilian.exile_wilderness.world.globe.Globes.register(modBus); // placing on the ball: globe_density, globe_spread, the ground metric (#1617)
        // The Welkin draws the overworld's sun, moon and stars, so its sun is local too (docs/sky.md).
        com.cybersicilian.exile_core.sky.LocalSky.shareOverworldSky(com.cybersicilian.exile_wilderness.world.sky.Welkin.LEVEL.location());
        NeoForge.EVENT_BUS.addListener(LandmarkDiscovery::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.places.PartyDiscoveries::onTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.places.PartyDiscoveries::onLogout);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.tread.TreadDiscovery::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.tread.TreadPlanner::onLevelTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.tread.TreadBuilder::onLevelTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_wilderness.world.tread.TreadBuilder.onServerStopped());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_wilderness.world.tread.TreadPlanner.onServerStopped());
        // Wayworks plans towns on the host as the world is explored (#3488)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.LiveTowns::beforeStart);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.LiveTowns::onStarted);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.StructureStarts::bind);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.StructureStarts::unbind);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.StructureAudit::onStarted);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.LiveTowns::onStopping);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.wayworks.LiveTowns::onTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.places.Arrivals::changed); // arrival vistas (#1257)
        com.cybersicilian.exile_core.credits.Credits.about(com.cybersicilian.exile_wilderness.world.places.Discoveries::credit); // first finds in the credits
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.keep.CausewaySpits::onLevelTick); // Kaplan's Keep (#1944)
        NeoForge.EVENT_BUS.addListener(Charting::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(Charting::onRightClickBlock);
        com.cybersicilian.exile_core.skills.SocialUnlocks.onWelcome(LandmarkDiscovery::share);   // Social's Warm Welcome (#2104)
        // A bowl at a full tap point on a living rubber tree (Dynamic Trees pod, #7, #812).
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.block.RubberTapping::onRightClickBlock);
        // Cork oak bark stripping and regrowth on living Dynamic Trees trunks (#3269).
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.block.CorkStripping::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.block.CorkStripping::onLevelTick);
        NeoForge.EVENT_BUS.addListener(LandmarkCommands::register);
        com.cybersicilian.exile_wilderness.world.landmark.BladeStone.init();   // the blade in the stone (#1181)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.capital.Capitals::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.rings.RingAudit::register);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.rings.RingFloors::onFinalize);
        com.cybersicilian.exile_core.world.locality.Locality.rocks(
                com.cybersicilian.exile_wilderness.world.rock.CountryRockFeature::rockAt);
        NeoForge.EVENT_BUS.addListener(RingInstaller::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(RingInstaller::onServerStarted);
        // The disc: every dimension's border scaled from the overworld's and round, and the wind at its edge (2026-12-01).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW,
                com.cybersicilian.exile_wilderness.world.border.DimensionBorders::onServerStarted);
        // Places shown as latitude, longitude and altitude: the globe's frames, after the borders' rules are read.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW,
                com.cybersicilian.exile_wilderness.world.globe.GlobeFrames::onServerStarted);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.border.DimensionBorders::onLevelLoad);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_wilderness.world.border.DimensionBorders.onServerStopped());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_wilderness.world.rings.StructureSpacing.onServerStopped());
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.border.EdgeWind::onPlayerTick);
        // The Boundary Seas past the land's circle, and sailing over the square's edge to the opposite one (2026-12-01).
        com.cybersicilian.exile_wilderness.world.sea.SeaContinents.register(modBus);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.sea.SeaWrap::onPlayerTick);
        // The globe's layers (docs/globe.md, #1574, #1575): down through a floor, up through a roof, through the Core.
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.LayerCrossing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.LayerCrossing::onEntityTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.LayerCrossing::onBreak);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.LayerCrossing::onServerTick);
        // The Rising: the Cannon's bore through the lower layers, and the hatch that opens from below first (#1576).
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.RisingCrossing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_wilderness.world.globe.LayerCrossing.onServerStopped());
        com.cybersicilian.exile_wilderness.world.globe.SphereFields.register(modBus); // fields on the ball (#1614, #1618)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.globe.SphereBench::register); // flat against ball (#1637)
        // The Welkin, the cloud layer over the overworld (docs/welkin.md): great mountains run on above the clouds.
        com.cybersicilian.exile_wilderness.world.sky.SkyLayer.register(modBus);
        // Named geography (docs/worldgen.md, "Named geography"): regions, rivers, lakes and the places in them.
        NeoForge.EVENT_BUS.addListener(Places::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(Places::onServerStarted); // towns' names, kept out of new draws
        NeoForge.EVENT_BUS.addListener(PlaceDiscovery::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlaceDiscovery::onLogout);
        NeoForge.EVENT_BUS.addListener(PlaceCommands::register);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_wilderness.world.worldmap.WorldMapCommand::register);
        NeoForge.EVENT_BUS.addListener(PlaceCommands::onServerStarted);
        modBus.addListener(Places::enqueueImc);
        modBus.addListener(Discoveries::onImc);
        modBus.addListener(PlaceSync::register);
        modBus.addListener(com.cybersicilian.exile_wilderness.world.atlas.FantasyOverlaySync::register); // fantasy atlas overlays (#3207)
        modBus.addListener(com.cybersicilian.exile_wilderness.world.gazetteer.Gazetteer::register); // the atlas's region entries (#1452)
        modBus.addListener(com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns::onImc);
        PlaceMaps.TYPES.register(modBus);
        Atlases.register(modBus);
        NeoForge.EVENT_BUS.addListener(PlaceMaps::onPlayerTick);
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::creativeTabs);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Vanilla publishes the direction map before filling it. Prime it on one thread before
        // structure workers rotate jigsaws (Wind Shrine, #3627).
        event.enqueueWork(() -> {
            for (var transform : com.mojang.math.OctahedralGroup.values()) {
                for (var direction : net.minecraft.core.Direction.values()) {
                    java.util.Objects.requireNonNull(transform.rotate(direction));
                }
            }
        });
        event.enqueueWork(WildBlocks::addSignBlocks);
        event.enqueueWork(com.cybersicilian.exile_wilderness.block.trap.Traps::addBlockEntityBlocks); // spill trap, conjuring frame (#1878)
        event.enqueueWork(com.cybersicilian.exile_wilderness.block.DyePlants::registerPots);
        event.enqueueWork(com.cybersicilian.exile_wilderness.block.WildOres::readHostedAsBase);   // #3129
        // Wayworks draws Distant Horizons' far terrain from the seed instead of generated chunks (#3451).
        if (ModList.get().isLoaded("distanthorizons")) {
            com.cybersicilian.exile_wilderness.world.wayworks.far.DhFarTerrain.register();
        }
        if (ModList.get().isLoaded("terrablender")) {
            // Its own class, so TerraBlender's types only load when TerraBlender is present.
            event.enqueueWork(com.cybersicilian.exile_wilderness.world.TerraBlenderCompat::registerRegions);
        } else {
            LOGGER.warn("TerraBlender is not installed, so the redwood grove will not generate.");
        }
    }

    private void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS || event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            WildBlocks.ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            com.cybersicilian.exile_wilderness.entity.WildEntities.SEA_EGGS.values().forEach(egg -> event.accept(egg.get()));
        }
    }
}
