package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import java.util.List;
import java.util.Optional;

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

    /**
     * A site, its block position on the map, its current name ({@code calc.SiteNames}; empty when it has none), and what
     * its books may say of it ({@link SiteAccount}, #1634; empty in a world made before accounts were kept).
     */
    public record Placed(Site site, LandSurvey.Spot at, String name, Optional<SiteAccount> account) {
        public Placed(Site site, LandSurvey.Spot at, String name) {
            this(site, at, name, Optional.empty());
        }
    }
}
