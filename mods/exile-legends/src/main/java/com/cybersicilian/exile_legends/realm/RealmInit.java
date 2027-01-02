package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_legends.realm.client.RealmMapLayer;
import net.minecraft.world.level.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The realms' history at a new world's creation (docs/realms.md R3, #1421), its seasons in play (R4, #1423), and its
 * law on the roads between towns (R3, {@link RealmTrade}) and over them ({@link RealmCourts}), and the realms' borders
 * on the atlas (R1, {@link RealmMap}).
 */
public final class RealmInit {
    static final GameRules.Key<GameRules.BooleanValue> SKIP_HISTORY = GameRules.register("exileSkipHistory",
            GameRules.Category.MISC, GameRules.BooleanValue.create(false));

    private RealmInit() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(RealmPeoples.INSTANCE);
            e.addListener(ArtifactMaterialReload.INSTANCE);
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RealmCommand.register(e.getDispatcher()));
        WorldPrep.beforeSpawn(RealmHistory::beforeSpawn);
        // The judge and the host writer install during ServerStarted, after world preparation.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                (net.neoforged.neoforge.event.server.ServerStartedEvent e) -> RealmLore.started(e.getServer()));
        RealmSitesShown.init();   // the ledger's sites to worldgen: capitals on their seats (#1685)
        RealmSeasons.init();
        RealmStory.init();    // the ledger as the story reads it, live (#1660)
        RealmBible.init();    // the writer's world bible, kept once a world (#3464)
        RealmHamlets.init();
        RealmHomes.init();    // the history's settlements as homes for new characters
        RealmTrade.init();
        RealmRoads.init();    // a realm's towns joined by roads to its capitals (Ian, 2026-12-03)
        RealmCourts.init();   // the courts over each town, for the law's warrants (docs/crime/realm.md)
        RealmPages.init();    // the Ledger's Realm page (#2318)
        modBus.addListener(CouncilNetwork::register);
        RealmOrders.init();   // map-table folio & letter-reply realm orders (#2310)
        Archive.init(modBus);     // the Archive room's lectern: the Chronicle as bound volumes (#1428)
        RealmMap.init(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("exile_wilderness")) {
            NeoForge.EVENT_BUS.addListener(AtlasBorders::tick);
        }
        NeoForge.EVENT_BUS.addListener(RealmMarks::onTick);      // boundary stones on the roads, banners in seat halls (#1420)
        NeoForge.EVENT_BUS.addListener(RealmMarks::onStopped);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(RealmMarksGameTest.class));    // the realms' borders and seats on the atlas (#1420)
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(RealmOrdersGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) RealmMapLayer.register();
    }
}
