package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

class DiscoveryXpTest {
    private static final int BORDER = 10000;

    private static DiscoveryXp shipped() {
        JsonObject o = GeoFixtures.json("overworld.json").getAsJsonObject("discovery_xp");
        return DiscoveryXp.parse(o);
    }

    @Test
    void findingEverythingOnceIsEnoughForNinetyNine() {
        DiscoveryXp xp = shipped();
        Cells cells = GeoFixtures.grid();
        double unit = xp.unit(cells, BORDER);
        double all = xp.total(unit, cells, BORDER);
        assertEquals(xp.budgetMultiple() * xp.level99(), all, 1.0);
        // #2975: with the census's real count of places the budget is 1.25 times level 99 (it was 2), so the Wake's
        // first finds stay a few levels each; found once each, the places still pass 99 with room to spare.
        assertTrue(all >= 1.2 * 13_034_431, "more than enough for level 99: " + all);
    }

    /** #1734: on the shipped globe the first Wake region to a new character is a few levels, not eighteen. */
    @Test
    void theWakesFirstFindsAreAFewLevels() {
        DiscoveryXp xp = shipped();
        Cells globe = GeoFixtures.globe(2027L);
        double unit = xp.unit(globe, BORDER);
        double wake = xp.xp(unit, "region", 0, true);
        double outlands = xp.xp(unit, "region", 4, true);
        System.out.printf("Wake region %.0f, Outlands region %.0f XP, first on the server%n", wake, outlands);
        assertTrue(wake > 600 && wake < 1200, "a Wake region, first on the server: " + wake);
        assertEquals(4, DiscoveryXp.ring(globe, 0, 10_010), "past the last ring pays as the last");
    }

    @Test
    void firstOnTheServerAndFurtherOutAreWorthMore() {
        DiscoveryXp xp = shipped();
        double unit = xp.unit(GeoFixtures.grid(), BORDER);
        double mine = xp.xp(unit, "region", 0, false);
        assertTrue(mine > 0);
        assertEquals(mine * (1 + xp.firstBonus()), xp.xp(unit, "region", 0, true), 1e-6);
        assertEquals(3 * mine, xp.xp(unit, "region", 1, false), 1e-6, "each ring is worth three of the one inside it");
        assertEquals(81 * mine, xp.xp(unit, "region", 4, false), 1e-6);
        assertTrue(xp.xp(unit, "landmark", 0, false) > xp.xp(unit, "lake", 0, false));
        assertEquals(0, xp.xp(unit, "nothing", 0, true));
    }
}
