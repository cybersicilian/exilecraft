package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Hands the history's sites to worldgen (#1685): before each start's spawn is prepared, after {@link RealmHistory} has
 * made a new world's history, every site of the saved ledger goes to Exile Core ({@link ExileServices#realmSites}) with
 * its place on the map and the name it bears now, spelled as the Chronicle spells it. The faction capitals stand on
 * their peoples' seats by it.
 */
final class RealmSitesShown {
    private RealmSitesShown() {}

    /** After RealmHistory's hook, so a new world's history is made first. */
    static void init() {
        WorldPrep.beforeSpawn(RealmSitesShown::show);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ExileServices.installRealmSites(RealmSites.NONE));
    }

    private static void show(MinecraftServer server) {
        Optional<RealmData.Made> made = RealmData.get(server).made();
        if (made.isEmpty()) {
            ExileServices.installRealmSites(RealmSites.NONE);
            return;
        }
        long seed = server.overworld().getSeed();
        List<RealmSites.Placed> out = new ArrayList<>();
        for (Site s : made.get().sites()) {
            out.add(new RealmSites.Placed(s, made.get().survey().at(s), SiteNames.current(PeopleNames.peoples(), seed, s)));
        }
        ExileServices.installRealmSites(new RealmSites(out));
    }
}
