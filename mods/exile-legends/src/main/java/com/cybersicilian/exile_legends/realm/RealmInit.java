package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.world.prep.WorldPrep;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The realms' history at a new world's creation (docs/realms.md R3, #1421), its seasons in play (R4, #1423), and its
 * law on the roads between towns (R3, {@link RealmTrade}) and over them ({@link RealmCourts}).
 */
public final class RealmInit {
    private RealmInit() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(RealmPeoples.INSTANCE));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RealmCommand.register(e.getDispatcher()));
        WorldPrep.beforeSpawn(RealmHistory::beforeSpawn);
        RealmSitesShown.init();   // the ledger's sites to worldgen: capitals on their seats (#1685)
        RealmSeasons.init();
        RealmHamlets.init();
        RealmHomes.init();    // the history's settlements as homes for new characters
        RealmTrade.init();
        RealmRoads.init();    // a realm's towns joined by roads to its capitals (Ian, 2026-12-03)
        RealmCourts.init();   // the courts over each town, for the law's warrants (docs/crime/realm.md)
        RealmPages.init();    // the Ledger's Realm page (#2318)
    }
}
