package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.RealmSites;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #3278: storied landmarks steer onto distinct matching ledger sites inside their ring (including {@link LandmarkKind#HEDGE_HUT}),
 * preferring sites with accounts and staying at least {@link HistorySeats#DISTINCT} blocks apart so each landmark matches
 * its own site within {@link HistorySeats#NEAR}.
 */
class HistorySeatsTest {
    private static RealmSites.Placed placed(int id, Site.Kind kind, String people, int x, int z, boolean storied) {
        Site site = new Site(new SiteId(id), kind, new LandId(0), Optional.empty(), Optional.empty(), Optional.empty(),
                new CultureId(people), Optional.empty(), new Cause(-1, id), Optional.empty(), List.of());
        Optional<SiteAccount> account = Optional.of(new SiteAccount(id, kind, people, "Place" + id,
                Optional.of("House Vell"), Optional.empty(), Optional.empty(), List.of(), Optional.empty(),
                Optional.empty(), storied ? List.of("Year 100, a line at Place" + id) : List.of()));
        return new RealmSites.Placed(site, new LandSurvey.Spot(x, z), "Place" + id, account);
    }

    @Test
    void sitesSteersDistinctLedgerSitesInsideRingAndMatchesBackWithinNear() {
        RealmSites sites = new RealmSites(List.of(
                placed(1, Site.Kind.ORDER_HOUSE, "starwatch", 1800, 0, false),
                placed(2, Site.Kind.WATCHTOWER, "starwatch", 1900, 50, true),   // within DISTINCT of site 1, storied -> picked first
                placed(3, Site.Kind.ORDER_HOUSE, "starwatch", -2000, 400, true),
                placed(4, Site.Kind.ORDER_HOUSE, "starwatch", 500, 0, true),    // inside inner radius -> excluded
                placed(5, Site.Kind.ORDER_HOUSE, "artificer", 2100, 0, true)    // wrong people -> excluded
        ));
        List<RealmSites.Placed> picked = HistorySeats.sites(sites, LandmarkKind.OBSERVATORY.culture.id(),
                LandmarkKind.OBSERVATORY.stands(), 1400, 3000, 3);
        assertEquals(List.of(2, 3), picked.stream().map(p -> p.site().id().v()).toList(),
                "storied site 2 beats nearby unstoried site 1, site 3 is distinct, out-of-ring and other-people excluded");
        for (RealmSites.Placed p : picked) {
            Optional<RealmSites.Placed> found = HistorySeats.site(sites, LandmarkKind.OBSERVATORY.culture.id(),
                    LandmarkKind.OBSERVATORY.stands(), p.at().x() + 120, p.at().z());
            assertTrue(found.isPresent(), "steered landmark resolves a ledger site within NEAR");
            assertEquals(p.site().id(), found.get().site().id(), "steered landmark resolves its own site");
        }
    }

    @Test
    void hedgeHutStandsForSettlerHamletsAndShrines() {
        assertFalse(LandmarkKind.HEDGE_HUT.stands().isEmpty(), "hedge hut stands for ledger sites");
        RealmSites sites = new RealmSites(List.of(
                placed(10, Site.Kind.SHRINE, "settler", 900, 400, true),
                placed(11, Site.Kind.HAMLET, "settler", -1000, 200, false)
        ));
        List<RealmSites.Placed> picked = HistorySeats.sites(sites, LandmarkKind.HEDGE_HUT.culture.id(),
                LandmarkKind.HEDGE_HUT.stands(), 500, 1600, 2);
        assertEquals(List.of(10, 11), picked.stream().map(p -> p.site().id().v()).toList());
    }
}
