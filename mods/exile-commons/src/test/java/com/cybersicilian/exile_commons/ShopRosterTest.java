package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.RegionalStaples;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster.Kind;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A town's roster of shops by size, land and people; odd lots that change; imports dearer the farther (#2281). */
class ShopRosterTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults()
            .add(new Commodity("salt", 6, 0.05, false, Tier.HAMLET, CommodityKind.REGIONAL))
            .add(new Commodity("gems", 200, 0.005, false, Tier.TOWN, CommodityKind.REGIONAL));
    private static final RegionalStaples LAND = RegionalStaples.defaults();

    private static RegionalStaples.Staples staples(Set<String> terrain, Set<String> ores) {
        return LAND.of(new RegionalStaples.Land(terrain, ores), GOODS);
    }

    @Test
    void aCoastVillageAndAMountainTownListDifferentShops() {
        List<Kind> coast = ShopRoster.roster(1, 7, Tier.VILLAGE, false, staples(Set.of("c:is_ocean", "c:is_beach"), Set.of()), false);
        List<Kind> mountain = ShopRoster.roster(2, 7, Tier.TOWN, false,
                staples(Set.of("c:is_mountain"), Set.of("c:ores/iron", "c:ores/diamond")), true);
        assertEquals(List.of(Kind.FISHMONGER, Kind.CHANDLER), coast);
        assertEquals(4, mountain.size());
        assertTrue(mountain.contains(Kind.SMELTER) && mountain.contains(Kind.GEM_DEALER), mountain.toString());
        assertTrue(mountain.contains(Kind.IMPORTER), "trade reaches it: " + mountain);
        assertNotEquals(coast, mountain);
    }

    @Test
    void aHamletHasNoRosterAndACapitalHasSpecialists() {
        RegionalStaples.Staples plains = staples(Set.of("c:is_plains"), Set.of());
        assertTrue(ShopRoster.roster(1, 1, Tier.HAMLET, false, plains, true).isEmpty());
        List<Kind> village = ShopRoster.roster(1, 1, Tier.VILLAGE, false, plains, false);
        List<Kind> capital = ShopRoster.roster(1, 1, Tier.VILLAGE, true, plains, false);
        assertEquals(2, village.size());
        assertEquals(4, capital.size());
        assertTrue(village.stream().noneMatch(k -> k.minTier == Tier.CITY));
    }

    @Test
    void twoTownsOfOneSizeOnOneLandStillDifferByPeopleOrSeed() {
        RegionalStaples.Staples plains = staples(Set.of("c:is_plains"), Set.of());
        Set<List<Kind>> rosters = new HashSet<>();
        for (long seed = 0; seed < 12; seed++) rosters.add(ShopRoster.roster(seed, seed * 31, Tier.CITY, false, plains, false));
        assertTrue(rosters.size() > 1, "twelve cities on the same plains should not all share one roster");
        assertEquals(ShopRoster.roster(5, 9, Tier.CITY, false, plains, false), ShopRoster.roster(5, 9, Tier.CITY, false, plains, false));
    }

    @Test
    void oddLotsChangeOverAWeek() {
        List<String> pool = List.of("cloth", "glass", "meals", "tools");
        Set<List<String>> seen = new HashSet<>();
        for (long day = 0; day < 7; day++) seen.add(ShopRoster.curios(pool, 99, day, 1));
        assertTrue(seen.size() >= 3, "a week should show at least three different odd lots: " + seen);
        assertEquals(ShopRoster.curios(pool, 99, 4, 1), ShopRoster.curios(pool, 99, 5, 1), "an odd lot stays two days");
        assertTrue(ShopRoster.curios(List.of(), 99, 0, 2).isEmpty());
        assertEquals(2, ShopRoster.curios(pool, 99, 0, 2).size());
    }

    @Test
    void anImportIsDearerTheFartherItCame() {
        assertTrue(ShopRoster.importFactor(0) > 1.0);
        assertTrue(ShopRoster.importFactor(2000) > ShopRoster.importFactor(500));
        assertEquals(3.0, ShopRoster.importFactor(1_000_000), 1e-9);
        assertEquals(1, ShopRoster.daysAway(10));
        assertEquals(3, ShopRoster.daysAway(1000));
    }
}
