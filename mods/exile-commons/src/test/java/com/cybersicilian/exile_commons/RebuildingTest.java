package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.town.Rebuilding;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RebuildingTest {
    @AfterEach void clearKit() { Rebuilding.kit = null; }

    private static Settlement hub(boolean builder) {
        Settlement s = new Settlement(UUID.randomUUID(), "Hub", 0);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.profession = builder ? "builder" : "farmer";
        s.people.add(p);
        s.market.setStock("timber", 100);
        s.market.setStock("stone", 100);
        s.rebuilding.derelicts.add(1L);
        s.rebuilding.plots.add(2L);
        return s;
    }

    private static void days(Settlement s, int n) { for (int i = 0; i < n; i++) s.rebuilding.workDay(s); }

    @Test
    void repairsFirstThenPlotAndPaysFromStock() {
        Rebuilding.kit = (k, site, n) -> true;
        Settlement s = hub(true);
        days(s, 3);
        assertEquals(1, s.freeBedrooms);
        assertEquals(Rebuilding.Kind.REPAIR, s.rebuilding.pending.get(0).kind());
        assertEquals(92, s.market.stock("timber"), 1e-9);
        days(s, 7);
        assertEquals(2, s.freeBedrooms);
        assertEquals(Rebuilding.Kind.BUILD, s.rebuilding.pending.get(1).kind());
        assertEquals(68, s.market.stock("timber"), 1e-9);
    }

    @Test
    void noKitMeansRepairsOnly() {
        Settlement s = hub(true);
        days(s, 30);
        assertEquals(1, s.freeBedrooms);
    }

    @Test
    void noBuilderOrNoStockMeansNoGrowth() {
        Rebuilding.kit = (k, site, n) -> true;
        Settlement s = hub(false);
        days(s, 30);
        assertEquals(0, s.freeBedrooms);
        Settlement poor = hub(true);
        poor.market.setStock("timber", 0);
        days(poor, 30);
        assertEquals(0, poor.freeBedrooms);
    }
}
