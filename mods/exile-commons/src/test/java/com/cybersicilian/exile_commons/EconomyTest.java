package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.PriceRule;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_core.purse.BeadText;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EconomyTest {
    @Test
    void coinsSplitAndFormat() {
        assertArrayEquals(new long[] {5, 20, 1, 0}, Coins.split(1_2005));
        assertEquals("8\uEAB1 3\uEAB0", Coins.format(803));
        assertEquals("1\uEAB2 20\uEAB1 5\uEAB0", Coins.format(12_005));
        assertEquals("1\uEAB3 1\uEAB0", Coins.format(1_000_001));
        assertEquals("0\uEAB0", Coins.format(0));
        assertEquals("Purse: 1 diamond bead 11 sapphire beads 8 topaz beads 3 garnet beads.",
                BeadText.readable("Purse: " + Coins.format(1_110_803) + "."));
        assertEquals(1_000_000, Coins.DIAMOND);
        assertEquals(123_456_789L, Coins.total(Coins.split(123_456_789L)));
    }

    @Test
    void eachDenominationUsesItsOwnItemTexture() throws Exception {
        var providers = resource("/assets/minecraft/font/default.json").getAsJsonArray("providers");
        for (Coins.Kind kind : Coins.Kind.values()) {
            String icon = Coins.format(kind.value).substring(1);
            assertEquals(1, icon.length());
            assertTrue(BeadText.isIcon(icon.charAt(0)));
            String path = "item/" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_bead.png";
            var provider = providers.asList().stream().map(p -> p.getAsJsonObject())
                    .filter(p -> p.get("type").getAsString().equals("bitmap"))
                    .filter(p -> p.getAsJsonArray("chars").get(0).getAsString().equals(icon))
                    .findFirst().orElseThrow();
            assertEquals("exile_commons:" + path, provider.get("file").getAsString());
            assertNotNull(getClass().getResource("/assets/exile_commons/textures/" + path));
        }
    }

    @Test
    void priceFollowsStockWithinBounds() {
        assertEquals(1.0, PriceRule.multiplier(10, 10), 1e-9);
        assertEquals(PriceRule.CEILING, PriceRule.multiplier(0, 10));
        assertEquals(PriceRule.FLOOR, PriceRule.multiplier(10_000, 10));
        assertTrue(PriceRule.multiplier(5, 10) > 1.0);
        assertTrue(PriceRule.multiplier(20, 10) < 1.0);
        assertEquals(1, PriceRule.unitPrice(1, 1_000, 1)); // never below one copper
    }

    @Test
    void dumpingAGlutWalksThePriceDownAndEmptiesTheTill() {
        Commodity wheat = new Commodity("grain", 4, 0.5, true, Tier.HAMLET);
        Market m = new Market(200);
        double target = Market.target(wheat, 10, 0); // 20 units
        m.setStock("grain", 20);
        long first = m.price(wheat, target);
        Market.Trade t = m.sellToTown(wheat, 1_000, target, 1.0);
        assertTrue(t.units() < 1_000, "the treasury runs out before the whole chest sells");
        assertTrue(m.treasury() < first, "the till is nearly empty");
        assertEquals(1, m.price(wheat, target), "a glut sinks to the floor price");
        assertEquals(200 - m.treasury(), t.coins());
    }

    @Test
    void famineRaisesFoodToFourTimes() {
        Commodity wheat = new Commodity("grain", 4, 0.5, true, Tier.HAMLET);
        Market m = new Market(0);
        assertEquals(16, m.price(wheat, Market.target(wheat, 10, 0)));
    }

    @Test
    void buyingIsLimitedByStockAndBudget() {
        Commodity tools = CommodityRegistry.defaults().require("tools");
        Market m = new Market(0);
        m.setStock("tools", 3);
        Market.Trade t = m.buyFromTown(tools, 10, 1.0, 1.0, 1_000_000);
        assertEquals(3, t.units());
        assertEquals(t.coins(), m.treasury());
        m.setStock("tools", 3);
        Market.Trade poor = m.buyFromTown(tools, 3, 1.0, 1.0, 10);
        assertEquals(0, poor.units());
    }

    @Test
    void tiersNeedPeopleAndBuildings() {
        assertEquals(Tier.HAMLET, Tier.of(5, Set.of()));
        assertEquals(Tier.VILLAGE, Tier.of(20, Set.of()));
        assertEquals(Tier.TOWN, Tier.of(20, Set.of("mill", "smithy")));
        assertEquals(Tier.TOWN, Tier.of(40, Set.of("mill", "smithy")));
        assertEquals(Tier.CITY, Tier.of(30, Set.of("mill", "smithy", "train_station", "powered_workshop")));
        assertEquals(3, Tier.VILLAGE.townKeepSide());
        assertEquals(7, Tier.CITY.townKeepSide());
        assertEquals(0, Tier.HAMLET.townKeepSide());
    }

    private static JsonObject resource(String path) throws Exception {
        try (var in = EconomyTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** A shopkeeper sells the first item of its product's tag, so every commodity needs a filled tag (#593). */
    @Test
    void everyCommodityHasAFilledItemTag() throws Exception {
        JsonObject goods = resource("/data/exile_commons/exile/economy/defaults.json").getAsJsonObject("commodities");
        for (var good : goods.entrySet()) {
            String[] tag = good.getValue().getAsJsonObject().get("tag").getAsString().split(":", 2);
            var values = resource("/data/" + tag[0] + "/tags/item/" + tag[1] + ".json").getAsJsonArray("values");
            assertFalse(values.isEmpty(), good.getKey());
        }
    }
}
