package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Forgery;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.PriceLevel;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.WorldEconomy;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class InflationTest {
    static final PriceLevel.Params P = PriceLevel.Params.DEFAULTS;

    @AfterEach
    void resetLevel() {
        Market.setPriceLevel(1.0);
    }

    @Test
    void targetFollowsMoneyAgainstDemandWithinBounds() {
        assertEquals(1.0, PriceLevel.target(P, 1_000, 1_000), 1e-9);
        assertEquals(2.0, PriceLevel.target(P, 4_000, 1_000), 1e-9); // sqrt(4)
        assertEquals(P.max(), PriceLevel.target(P, 1e12, 1_000));
        assertEquals(P.min(), PriceLevel.target(P, 0, 1_000));
        assertEquals(1.0, PriceLevel.target(P, 5_000, 0)); // no economy yet: no signal
    }

    @Test
    void levelDriftsTowardTargetRatherThanJumping() {
        double l = PriceLevel.step(P, 1.0, 2.0);
        assertTrue(l > 1.0 && l < 1.1, "one day closes a tenth of the log gap: " + l);
        for (int i = 0; i < 200; i++) l = PriceLevel.step(P, l, 2.0);
        assertEquals(2.0, l, 1e-3);
    }

    @Test
    void richerTownsAndHigherLevelsAbsorbMoreCoin() {
        CommodityRegistry goods = CommodityRegistry.defaults();
        double hamlet = PriceLevel.dailySpend(goods.all(), Tier.HAMLET);
        double city = PriceLevel.dailySpend(goods.all(), Tier.CITY);
        assertTrue(city > hamlet && hamlet > 0);
        assertTrue(PriceLevel.playerReserve(P, 30) > PriceLevel.playerReserve(P, 1) * 100);
    }

    @Test
    void printingMoneyRaisesPricesAndUpkeep() {
        WorldEconomy e = new WorldEconomy();
        UUID player = UUID.randomUUID();
        e.see(player, 500, 1, 0); // holds exactly the reserve for level 1
        WorldEconomy.Census town = new WorldEconomy.Census(0, 0);
        assertEquals(1.0, e.day(P, town, 1).level(), 1e-9);
        WorldEconomy.Report r = null;
        for (int d = 2; d < 40; d++) {
            e.see(player, 50_000, 1, d); // a hundredfold, as if from forgery; online, so seen each day
            r = e.day(P, town, d);
        }
        assertTrue(r.level() > 2.5, "price level should climb toward its 4x cap: " + r.level());
        assertTrue(e.history().size() <= WorldEconomy.HISTORY_DAYS);

        Commodity grain = new Commodity("grain", 10, 0.5, true, Tier.HAMLET);
        Market m = new Market(0);
        m.setStock("grain", 10);
        long before = m.price(grain, 10);
        Market.setPriceLevel(r.level());
        assertEquals(Math.round(before * r.level()), m.price(grain, 10));
        ChunkKeeping.Claim claim = new ChunkKeeping.Claim(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                true, 0, 0, 0, 0);
        assertEquals(Math.round(ChunkKeeping.OUTPOST_FEE_PER_CHUNK * r.level()), claim.dailyFee());
    }

    @Test
    void playersGoneLongerThanTheWindowDropOutOfTheCensus() {
        WorldEconomy e = new WorldEconomy();
        e.see(UUID.randomUUID(), 1_000_000, 1, 0);
        double[] md = e.moneyAndDemand(P, new WorldEconomy.Census(10, 20), P.activeDays() + 1);
        assertEquals(10, md[0]);
        assertEquals(20, md[1]);
    }

    @Test
    void forgeryIsGatedBySmithingAndImprovesWithIt() {
        Forgery.Params f = Forgery.Params.DEFAULTS;
        Forgery.Blank silver = Forgery.DEFAULT_BLANKS.get(Coins.Kind.SILVER);
        assertTrue(Forgery.quality(f, silver, silver.minSmithing() - 1).isEmpty());
        assertEquals(50, Forgery.quality(f, silver, silver.minSmithing()).orElseThrow());
        assertEquals(100, Forgery.quality(f, silver, 99).orElseThrow());
        assertEquals(Forgery.DEFAULT_BLANKS.get(Coins.Kind.GOLD), Forgery.blankFor(Forgery.DEFAULT_BLANKS, "c:ingots/brass").orElseThrow());
    }

    @Test
    void goodForgeriesAndTradeSkillPassMoreOftenButBigHandfulsDrawScrutiny() {
        Forgery.Params f = Forgery.Params.DEFAULTS;
        double crude = Forgery.catchChance(f, 50, 1, 1);
        double fine = Forgery.catchChance(f, 95, 1, 1);
        double fineTrader = Forgery.catchChance(f, 95, 99, 1);
        assertTrue(crude > fine && fine > fineTrader);
        assertEquals(f.floorChance(), Forgery.catchChance(f, 100, 99, 1), 1e-9); // never perfectly safe
        assertTrue(Forgery.catchChance(f, 95, 1, 64) > fine * 3);
        assertEquals(0, Forgery.catchChance(f, 50, 1, 0));
    }
}
