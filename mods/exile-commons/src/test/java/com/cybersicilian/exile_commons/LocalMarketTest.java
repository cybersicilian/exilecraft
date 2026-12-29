package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.trade.LocalMarket;
import com.cybersicilian.exile_commons.economy.trade.RegionalStaples;
import com.cybersicilian.exile_commons.town.Employment;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LocalMarketTest {
    private final CommodityRegistry goods = CommodityRegistry.defaults();
    private final Settlement town = new Settlement(UUID.randomUUID(), "Cove", 0);

    private Townsperson resident(String job) {
        var person = new Townsperson(UUID.randomUUID(), null);
        person.profession = job;
        town.people.add(person);
        return person;
    }

    @Test
    void oneFreeHandThenAWorkerAndNoIneligibleSubstitutes() {
        resident("guard");
        resident("lamplighter");
        resident(null).grownOn = town.day + 1;
        resident(null).post = 10L;
        resident(null).employment = new Employment(1, "overworld", town.id, Wages.Account.hired(0));
        town.people.add(new Townsperson(UUID.randomUUID(), "test:envoy"));
        assertNull(LocalMarket.keeper(town));
        var worker = resident("butcher");
        var seller = resident(null);
        var second = resident(null);
        assertSame(seller, LocalMarket.keeper(town));
        town.people.remove(seller);
        assertSame(second, LocalMarket.keeper(town));
        town.people.remove(second);
        assertSame(worker, LocalMarket.keeper(town));
    }

    @Test
    void coastalFoundersBringFiniteLocalGoodsAndNoMoney() {
        for (int i = 0; i < 3; i++) resident(null);
        var coast = RegionalStaples.defaults().of(new RegionalStaples.Land(Set.of("c:is_ocean"), Set.of()), goods);
        LocalMarket.provision(town, coast, goods, id -> true);
        assertEquals(2, town.market.stockView().size());
        assertEquals(8, town.market.stock("fish"));
        assertEquals(0, town.market.treasury());
        var fish = goods.require("fish");
        double reserve = TownWants.reserve(town, fish);
        var lot = ShopLots.sells(town.market, fish, town.target(fish), LocalMarket.UNITS, 1, reserve).orElseThrow();
        ShopLots.apply(town.market, lot);
        assertEquals(8 - lot.units(), town.market.stock("fish"));
        assertTrue(town.market.stock("fish") >= reserve);
        assertEquals(lot.copper(), town.market.treasury());
    }

    @Test
    void skipLockedAndUnmappedGoodsWithoutDuplicatingFallbacks() {
        var land = new RegionalStaples.Staples(List.of("ore", "fish", "grain"), Set.of());
        LocalMarket.provision(town, land, goods, id -> !id.equals("fish"));
        assertEquals(Set.of("grain", "timber"), town.market.stockView().keySet());
        assertEquals(8, town.market.stock("grain"));
    }

    @Test
    void theLocalBasketCanSellBelowTargetButNeverFromTheReserve() {
        assertTrue(LocalMarket.offers(3, 12, 2, true));
        assertFalse(LocalMarket.offers(3, 12, 2, false));
        assertFalse(LocalMarket.offers(2.9, 12, 2, true));
    }

    @Test
    void theSupplyGestureShowsTheMissingWholeUnitsAndRespondsToRestocking() {
        for (int i = 0; i < 3; i++) resident(null);
        var grain = new CommodityRegistry().add(goods.require("grain")).add(goods.require("meals"));
        town.market.setStock("grain", 0.5);
        var need = LocalMarket.need(town, grain, id -> true).orElseThrow();
        assertEquals("grain", need.good());
        assertEquals(1, need.missing());
        assertEquals(1.0 / 3, need.fill(), 0.0001);
        assertTrue(LocalMarket.need(town, grain, id -> false).isEmpty());
        town.market.addStock("grain", 1);
        assertTrue(LocalMarket.need(town, grain, id -> true).isEmpty());
    }

    @Test
    void aSmallTreasuryCanBuyALittleWithoutOverdrawing() {
        for (int i = 0; i < 3; i++) resident(null);
        var grain = goods.require("grain");
        assertTrue(LocalMarket.bid(town, grain, 64, false).isEmpty());
        town.market.addTreasury(8);
        assertTrue(ShopLots.buys(town.market, grain, town.target(grain), 8).isEmpty());
        var lot = LocalMarket.bid(town, grain, 64, false).orElseThrow();
        assertEquals(1, lot.units());
        ShopLots.apply(town.market, lot);
        assertEquals(8 - lot.copper(), town.market.treasury());
        assertTrue(town.market.treasury() >= 0);
    }
}
