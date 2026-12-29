package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.GrowthReport;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GrowthReportTest {
    private final Settlement s = new Settlement(UUID.randomUUID(), "Bell", 0);
    private final CommodityRegistry goods = CommodityRegistry.defaults();

    private GrowthReport report() { return GrowthReport.of(s, goods); }

    @Test void admissionsFollowPlacesRatherThanRawBedCount() {
        s.freeBeds = 5;
        assertEquals(0, report().openings());
        s.freeBedrooms = 2;
        s.workSites.add("farmer");
        assertEquals("farmer", report().trade().orElseThrow());
        assertFalse(report().fed());
        assertTrue(s.step(goods, Profession.defaults(), UUID::randomUUID).newcomer().isPresent());
        assertEquals(1, report().residents());
        assertEquals(1, report().openings());
        assertTrue(report().trade().isEmpty());
        var shut = Settlement.SHUT;
        try {
            Settlement.SHUT = t -> t == s;
            assertTrue(report().closed());
            assertEquals(0, report().openings());
            assertEquals(1, s.freeBedrooms);
        } finally {
            Settlement.SHUT = shut;
        }
    }

    @Test void countUnhousedLocalsAndCheckExactFoodAndMoodEdges() {
        Townsperson local = new Townsperson(UUID.randomUUID(), null);
        Townsperson keeper = new Townsperson(UUID.randomUUID(), null);
        local.housed = keeper.housed = false;
        keeper.post = 123L;
        s.people.addAll(List.of(local, keeper));
        assertEquals(1, report().unhoused());
        s.market.setStock("grain", 3);
        assertFalse(report().fed());
        s.market.setStock("grain", 4);
        assertTrue(report().fed());
        local.needs.modifier = -20;
        assertTrue(report().content());
        local.needs.modifier = -21;
        assertFalse(report().content());
    }

    @Test void nextBoundaryListsOnlyMissingRequirementsAndEndsAtCity() {
        assertEquals(6, report().expansion().orElseThrow().shortBy());
        assertEquals(128, report().expansion().orElseThrow().radius());
        for (int i = 0; i < 15; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.tier = Tier.VILLAGE;
        s.features.add("mill");
        var next = report().expansion().orElseThrow();
        assertEquals(160, next.radius());
        assertEquals(0, next.shortBy());
        assertEquals(List.of("smithy"), next.missing());
        s.features.add("smithy");
        assertTrue(report().expansion().orElseThrow().ready());
        s.tier = Tier.TOWN;
        var city = report().expansion().orElseThrow();
        assertEquals(192, city.radius());
        assertEquals(15, city.shortBy());
        assertEquals(List.of("powered_workshop", "train_station"), city.missing());
        s.tier = Tier.CITY;
        assertTrue(report().expansion().isEmpty());
    }
}
