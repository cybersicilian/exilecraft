package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import java.util.List;

/**
 * The sites the world's history left (#1677, #1685), each where it stands on the map and by the name it bears now, as
 * Exile Legends kept them when the world was made: a snapshot it installs before the spawn is prepared
 * ({@link ExileServices#installRealmSites}), so worldgen can build to the ledger on any thread. {@link #NONE} in a
 * world made without a history.
 */
public record RealmSites(List<Placed> sites) {
    public static final RealmSites NONE = new RealmSites(List.of());

    public RealmSites {
        sites = List.copyOf(sites);
    }

    /** A site, its block position on the map, and its current name ({@code calc.SiteNames}; empty when it has none). */
    public record Placed(Site site, LandSurvey.Spot at, String name) {
    }
}
