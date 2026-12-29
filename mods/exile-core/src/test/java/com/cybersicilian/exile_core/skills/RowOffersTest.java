package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RowOffersTest {
    private static final Draft.Card KIT = new Draft.Card(Draft.Kind.PERK, "tailoring.expedition_kit");
    private static final Draft.Card PACKRAT = new Draft.Card(Draft.Kind.FEAT, "packrat");

    @Test void personalCapacityDoesNotDependOnWornStorage() {
        for (int source = 0; source < 3; source++) {
            Progress p = new Progress();
            if (source == 1) p.restoreBoon("packrat");
            if (source == 2) p.restoreFeat("packrat");
            for (int tailoring = 0; tailoring <= 2; tailoring++) {
                int extra = Math.min(2, tailoring + (source == 0 ? 0 : 1));
                RowOffers offers = new RowOffers(p, tailoring);
                assertEquals(extra < 2, offers.test(KIT));
                assertEquals(extra < 2, offers.test(PACKRAT));
                assertTrue(offers.test(new Draft.Card(Draft.Kind.PERK, "tailoring.pouches")));
                assertTrue(offers.test(new Draft.Card(Draft.Kind.FEAT, "wayfinder")));
                int rows = Inventory.openRows(tailoring + (p.hasFeat("packrat") ? 1 : 0));
                assertEquals(18 - extra * 9, Inventory.lockedSlots(rows).length);
                for (int bag : new int[]{0, 9, 18, 27, 36}) {
                    assertEquals(18 + extra * 9 + bag, Inventory.carried(rows, bag));
                }
            }
        }
    }

    @Test void unusedRowGivesItsPlaceToAKnackAndNeverEntersSeen() {
        Skill skill = Skill.TAILORING;
        var pockets = new Perks.Node("tailoring.pouches", skill, "Pouches", "", "travel", "tailoring.root", 40, false);
        var glider = new Perks.Node("tailoring.glider", skill, "Glider", "", "travel", pockets.id(), 65, false);
        var kit = new Perks.Node(KIT.id(), skill, "Expedition Kit", "", "travel", "tailoring.glider", 90, true);
        var trees = List.of(new Perks.Constellation(skill, List.of(Perks.Constellation.root(skill, "Tailoring", ""), pockets, glider, kit)));
        for (boolean packrat : new boolean[]{true, false}) {
            Progress p = new Progress();
            p.restoreDrafts(0, 1);
            p.restoreXp(skill, XpCurve.xpForLevel(90));
            p.restorePerk("tailoring.pouches");
            p.restorePerk("tailoring.glider");
            if (packrat) p.restoreBoon("packrat");
            assertTrue(p.eligible(trees, List.of()).contains(KIT));
            var cards = p.deal(trees, List.of(), Set.of("a", "b", "c"), Set.of(),
                    new SplittableRandom(42), new RowOffers(p, 1));
            assertEquals(Draft.PERKS, cards.size());
            assertEquals(!packrat, cards.contains(KIT.key()));
            assertEquals(!packrat, p.seen().contains(KIT.key()));
        }
    }

    @Test void legacyPicksRemainAndFullTailoringDoesNotOfferPackrat() {
        Progress p = new Progress();
        p.restoreDrafts(0, 1);
        p.restorePerk(KIT.id());
        p.restorePerk("tailoring.pouches");
        var cards = p.deal(List.of(), List.of("packrat"), Set.of("a", "b", "c"), Set.of(),
                new SplittableRandom(5), new RowOffers(p, 2));
        assertEquals(Draft.PERKS, cards.size());
        assertFalse(cards.contains(PACKRAT.key()));
        assertTrue(p.has(KIT.id()));
    }
}
