package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The seasonal economy in Commons' own day (docs/seasons.md § N1, N2; #2237, #2238). */
class SeasonsTest {
    private static final List<Double> GRAIN = List.of(0.0, 0.0, 0.0, 0.5, 0.5, 6.0, 3.0, 1.0, 1.0, 0.0, 0.0, 0.0);
    private static final CommodityRegistry GOODS = new CommodityRegistry()
            .add(new Commodity("grain", 2, 0.5, true, Tier.HAMLET, CommodityKind.STAPLE, 0.003, GRAIN))
            .add(new Commodity("meat", 6, 0.2, true, Tier.HAMLET, CommodityKind.STAPLE, 0.05, List.of()))
            .add(new Commodity("timber", 3, 0.3, false, Tier.HAMLET, CommodityKind.STAPLE))
            .add(new Commodity("salt", 3, 0.05, false, Tier.HAMLET, CommodityKind.STAPLE))
            .add(new Commodity("stores", 8, 0.2, true, Tier.HAMLET, CommodityKind.CRAFTED, 0.005, List.of()));
    private static final Map<String, Profession> JOBS = Map.of(
            "farmer", new Profession("farmer", RoomType.FARMHOUSE, "grain", 3, Map.of(), "farming", "timber", false),
            "preserver", new Profession("preserver", RoomType.KITCHEN, "stores", 2,
                    Map.of("meat", 0.5, "salt", 0.1), "cooking", null, true));

    /** The season in the north at the start of a month, at the poles' full swing. */
    private static LocalSeason month(int m) {
        return new LocalSeason(m, Season.values()[m / 3], m * 14, m * 14, 1);
    }

    private static Settlement town(String trade, LocalSeason season) {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 0);
        s.rooms.put(RoomType.FARMHOUSE, 1);
        s.rooms.put(RoomType.KITCHEN, 1);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.profession = trade;
        s.people.add(p);
        s.season = season;
        return s;
    }

    private static Map<String, Double> made(String trade, LocalSeason season) {
        return town(trade, season).step(GOODS, JOBS, UUID::randomUUID).produced();
    }

    @Test
    void grainComesInAtReaping() {
        double even = made("farmer", null).get("grain");
        assertEquals(6 * even, made("farmer", month(5)).get("grain"), 1e-9);
    }

    @Test
    void farmersFellTimberInWinter() {
        Map<String, Double> winter = made("farmer", month(10));
        assertNull(winter.get("grain"));
        assertTrue(winter.get("timber") > 0, "the winter's work is felling");
    }

    @Test
    void theEquatorHasAnEvenYear() {
        LocalSeason equator = new LocalSeason(4, Season.SUMMER, 60, 140, 0);
        assertEquals(made("farmer", null).get("grain"), made("farmer", equator).get("grain"), 1e-9);
    }

    @Test
    void thePreserverSaltsOnlyTheSurplus() {
        Settlement s = town("preserver", null);
        double keep = s.target(GOODS.require("meat"));
        s.market.setStock("meat", keep + 0.5);
        s.market.setStock("salt", 10);
        double spare = (keep + 0.5) * (1 - 0.05) - keep; // over the town's own, after the day's spoil
        assertEquals(spare / 0.5, s.step(GOODS, JOBS, UUID::randomUUID).produced().get("stores"), 1e-9,
                "only the spare meat is salted");
    }

    @Test
    void storesAreEatenLast() {
        Settlement s = town(null, null);
        s.market.setStock("grain", 0.5);
        s.market.setStock("stores", 3);
        s.step(GOODS, JOBS, UUID::randomUUID);
        assertEquals(0, s.market.stock("grain"), 1e-9);
        assertEquals(2.5, s.market.stock("stores"), 0.02, "half a unit of stores after the fresh, less a little spoil");
    }

    @Test
    void winterKeepsFoodLonger() {
        Settlement summer = town(null, month(4)), winter = town(null, month(10));
        for (Settlement s : List.of(summer, winter)) {
            s.people.clear(); // nobody eats: spoilage alone
            s.market.setStock("meat", 100);
            s.step(GOODS, JOBS, UUID::randomUUID);
        }
        assertEquals(95, summer.market.stock("meat"), 1e-9);
        assertEquals(97.5, winter.market.stock("meat"), 1e-9);
    }

    /** Every yield curve in the pack's data has twelve months and averages 1, so a year's total is unchanged. */
    @Test
    void theDataCurvesAverageOne() throws Exception {
        var in = getClass().getResourceAsStream("/data/exile_commons/exile/economy/defaults.json");
        assertNotNull(in);
        JsonObject goods = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("commodities");
        int curves = 0;
        for (var e : goods.entrySet()) {
            if (!e.getValue().getAsJsonObject().has("season_yield")) continue;
            var y = e.getValue().getAsJsonObject().getAsJsonArray("season_yield");
            assertEquals(12, y.size(), e.getKey());
            double sum = 0;
            for (var v : y) sum += v.getAsDouble();
            assertEquals(12, sum, 1e-9, e.getKey() + " averages 1");
            curves++;
        }
        assertTrue(curves >= 6);
        assertTrue(goods.has("stores"));
    }
}
