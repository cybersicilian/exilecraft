package com.cybersicilian.exile.compat;

import com.cybersicilian.exile.compat.extinguish.Extinguishing;
import com.cybersicilian.exile.compat.extinguish.Snuffed;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Compatibility patches between third-party mods. Most of the work is in mixins (see {@link CompatPatch}); the
 * extinguishing patch ({@code extinguish/}) registers snuffed twins of other mods' burning blocks and puts flames out
 * where the Aether forbids fire.
 */
@Mod(ExileCompat.MOD_ID)
public final class ExileCompat {
    public static final String MOD_ID = "exile_compat";

    public ExileCompat(IEventBus modBus) {
        modBus.addListener(Snuffed::register);
        if (CompatPatch.FILTER_TIERS.active()) {
            if (net.neoforged.fml.ModList.get().isLoaded("exile_core"))
                com.cybersicilian.exile.compat.filters.CoreSelectors.install(modBus);
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.filters.TieredFilterGameTest.class));
            if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT)
                com.cybersicilian.exile.compat.filters.FilterTabs.install();
        }
        if (CompatPatch.ARS_ITEM_RULES.active())
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.filters.FilterRulesGameTest.class));
        if (CompatPatch.NETWORK_ITEM_RULES.active())
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.filters.NetworkRulesGameTest.class));
        if (CompatPatch.COMPACT_BENCHES.active()) {
            modBus.addListener(com.cybersicilian.exile.compat.benches.BenchCushion::register);
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.benches.BenchMigrationGameTest.class));
        }
        NeoForge.EVENT_BUS.addListener(Extinguishing::onPlace);
        if (net.neoforged.fml.ModList.get().isLoaded("celestech")) NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile.compat.celestech.StellarArrival::onTick);  // #1766
        if (CompatPatch.ACCESSORIES_PLAYER_SLOTS.active()) com.cybersicilian.exile.compat.accessories.PoolKinds.install();
        if (CompatPatch.NUMISMATICS.active()) com.cybersicilian.exile.compat.numismatics.TownSalepoints.install();  // #3283
        if (CompatPatch.SABLE_PLACED_ABOARD.active()) NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile.compat.sable.PlacedAboard::onPlace);  // #907
        if (CompatPatch.BUILDER_HOVER.active()) {
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.flight.HoverGameTest.class));
        }
        if (CompatPatch.SABLE_SHIP_CROSSING.active()) {   // #1607
            com.cybersicilian.exile.compat.sable.ShipCrossing.install();
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.sable.ShipCrossingGameTest.class));
        }
        if (CompatPatch.TRADING_POST.active()) NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile.compat.tradingpost.MarketHallPost::onPlace);
        if (CompatPatch.ELECTRICITY_LAZY_TEXTURES.active()) com.cybersicilian.exile.compat.electricity.CameraTextures.install(modBus);
        if (CompatPatch.MANIFOLD_POLLUTION.active()) com.cybersicilian.exile.compat.manifold.ManifoldAir.install();
        if (CompatPatch.MANIFOLD_LINES.active()) {
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) ->
                    com.cybersicilian.exile.compat.manifold.ManifoldKeeper.start(e.getServer()));
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                    com.cybersicilian.exile.compat.manifold.ManifoldKeeper.stop());
            if (net.neoforged.fml.ModList.get().isLoaded("create")) com.cybersicilian.exile.compat.manifold.ManifoldBelts.install(); // #2400
        }
        if (CompatPatch.MANIFOLD_PACE.active()) com.cybersicilian.exile.compat.manifold.ManifoldPace.install();
        if (CompatPatch.MANIFOLD_RESEARCH.active()) com.cybersicilian.exile.compat.manifold.ManifoldResearchUnlocks.install(); // #1145
        if (CompatPatch.COSMONAUTICS_VACUUM_AIR.active()) com.cybersicilian.exile.compat.cosmonautics.VacuumAir.install(); // #942
        if (CompatPatch.SATISCRAFTORY_SCAN_READING.active()) com.cybersicilian.exile.compat.satiscraftory.ScannerReading.install(); // #2370
        if (CompatPatch.ZETA_SHARED_WRAPPERS.active()) com.cybersicilian.exile.compat.zeta.SharedWrappers.install(); // #1394
        if (CompatPatch.ONE_DODGE.active()) {
            com.cybersicilian.exile.compat.monsterexpansion.OneDodge.install();
            com.cybersicilian.exile.compat.monsterexpansion.DodgePerks.install();   // Dance Partner, Taunt, Roll With It (#2421)
        }
        if (net.neoforged.fml.ModList.get().isLoaded("monsterexpansion") && net.neoforged.fml.ModList.get().isLoaded("exile_core")) {
            com.cybersicilian.exile.compat.monsterexpansion.HuntAsks.install();   // the hunt on the quest tracker (#2711)
            com.cybersicilian.exile.compat.monsterexpansion.PackResistances.install();   // Core's fire/cold pips resist its elements (#1471)
        }
        if (com.cybersicilian.exile.compat.plan.Plans.active()) com.cybersicilian.exile.compat.plan.Plans.install(modBus);  // #2376
        // Vehicle parts in every pack wood and metal (#958): tracks for Steam 'n' Rails, pilots, steps and bars for B&W.
        if (CompatPatch.PACK_WOOD_TRACKS.active() || CompatPatch.PACK_METAL_TRAIN_PARTS.active()) {
            var parts = com.cybersicilian.exile.compat.trains.TrainPartsTable.load();
            if (CompatPatch.PACK_WOOD_TRACKS.active()) com.cybersicilian.exile.compat.trains.PackTracks.install(modBus, parts.tracks());
            if (CompatPatch.PACK_METAL_TRAIN_PARTS.active()) com.cybersicilian.exile.compat.trains.MetalTrainParts.install(modBus, parts.metals());
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.trains.TrainPartsGameTest.class));
        }
        // Robots and menders share one repair list (#1911); checked here, as the crew names Core's and MineTorio's types.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_core") && net.neoforged.fml.ModList.get().isLoaded("minetorio")) {
            com.cybersicilian.exile.compat.minetorio.RobotRepairs.install();
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.minetorio.RobotRepairsGameTest.class));
        }
        // MineTorio's robots use Create depots as their ends (#3399; mixin/minetorio DepotEnd*Mixin).
        if (CompatPatch.MINETORIO_DEPOT_ENDS.active()) {
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                    com.cybersicilian.exile.compat.minetorio.DepotEnds.clear());
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.minetorio.DepotEndsGameTest.class));
        }
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {  // its test names Commons types (#1129)
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile.compat.tradingpost.TradingPostGameTest.class));
        }
    }
}
