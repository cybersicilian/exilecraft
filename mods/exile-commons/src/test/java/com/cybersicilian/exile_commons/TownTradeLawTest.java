package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Law;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Shipment;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Stall;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Transport.Kind;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The law on the roads between towns (docs/realms.md R3; the realms' TradeLaw): free, tolled by a share, or shut. */
class TownTradeLawTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();

    @BeforeEach
    void steadyPrices() {
        Market.setPriceLevel(1.0);
    }

    @AfterEach
    void freeRoads() {
        TownTrade.setLaw(Law.FREE);
    }

    /** A town of 20 with plenty of grain and coin, and one of 20 with none of either good and coin to buy. */
    private static Stall[] grainTowns() {
        Market full = new Market(5_000);
        full.addStock("grain", 400);
        Market hungry = new Market(5_000);
        return new Stall[]{stall(full), stall(hungry)};
    }

    private static Stall stall(Market m) {
        return new Stall(UUID.randomUUID(), m, c -> Market.target(c, 20, 0));
    }

    private static Transport.Link road(Stall a, Stall b) {
        return link(a, b, Kind.ROAD);
    }

    private static Transport.Link link(Stall a, Stall b, Kind kind) {
        Transport.Link link = new Transport.Link(a.id(), b.id(), 300);
        link.built = kind;
        return link;
    }

    private static long coins(Stall... s) {
        long n = 0;
        for (Stall x : s) n += x.market().treasury();
        return n;
    }

    private static int units(List<Shipment> moved) {
        return moved.stream().mapToInt(Shipment::units).sum();
    }

    @Test
    void aShutRoadSendsNothingWhileAnOpenOneFeedsTheHungryTown() {
        Stall[] t = grainTowns();
        assertTrue(TownTrade.haul(road(t[0], t[1]), t[0], t[1], GOODS, Terms.CLOSED).isEmpty(), "an embargo or a war");
        assertEquals(0.0, t[1].market().stock("grain"));
        assertTrue(units(TownTrade.haul(road(t[0], t[1]), t[0], t[1], GOODS, Terms.FREE)) > 0);
        assertTrue(t[1].market().stock("grain") > 0);
    }

    @Test
    void aShareTollGoesToItsKeeperAndNoCoinIsMadeOrLost() {
        Stall[] t = grainTowns();
        long before = coins(t);
        // the importing town keeps the toll for its realm, as the realms' glue sets it
        Law customs = (seller, buyer) -> new Terms(true, 0, 100, buyer.market());
        List<Shipment> moved = TownTrade.haul(road(t[0], t[1]), t[0], t[1], GOODS, customs);
        long toll = moved.stream().mapToLong(Shipment::toll).sum();
        assertTrue(toll > 0, "a 10% toll was taken");
        long paid = moved.stream().mapToLong(Shipment::paid).sum();
        assertEquals(paid / 10, toll, "a tenth of the day's price, whole coppers, though grain sells for a few");
        assertEquals(before, coins(t), "coins only move");
    }

    @Test
    void aDearTollCarriesLessThanAFreeRoad() {
        Stall[] free = grainTowns();
        Stall[] dear = grainTowns();
        // a railway carries more than the gap needs, so the price, not the cargo, ends the day's trade
        int freely = units(TownTrade.haul(link(free[0], free[1], Kind.TRAIN), free[0], free[1], GOODS, Terms.FREE));
        Law steep = (seller, buyer) -> new Terms(true, 0, 250, buyer.market());
        int tolled = units(TownTrade.haul(link(dear[0], dear[1], Kind.TRAIN), dear[0], dear[1], GOODS, steep));
        assertTrue(tolled < freely, "a 25% toll stops the trade sooner: " + tolled + " against " + freely);
        assertTrue(dear[1].market().stock("grain") < free[1].market().stock("grain"),
                "so the town behind it holds less grain, and its price stays higher for longer");
    }

    @Test
    void eachWayHasItsOwnTerms() {
        Stall[] t = grainTowns();
        t[1].market().addStock("wool", 400);
        Law oneWay = (seller, buyer) -> seller == t[0] ? Terms.CLOSED : Terms.FREE;
        List<Shipment> moved = TownTrade.haul(road(t[0], t[1]), t[0], t[1], GOODS, oneWay);
        assertFalse(moved.isEmpty());
        assertTrue(moved.stream().allMatch(s -> s.from().equals(t[1].id())), "only the open way carried goods");
    }

    @Test
    void theRoadsAreFreeUntilALawIsSet() {
        assertSame(Law.FREE, TownTrade.law());
        Law shut = (seller, buyer) -> Terms.CLOSED;
        TownTrade.setLaw(shut);
        assertSame(shut, TownTrade.law());
        assertThrows(IllegalArgumentException.class, () -> new Terms(true, 0, 50, null), "a toll needs a keeper");
        assertThrows(IllegalArgumentException.class, () -> new Terms(true, 0, 1_001, new Market(0)));
        assertEquals(15_000, new Terms(true, 5, 100, new Market(0)).tollMilli(100), "thousandths of a copper");
    }
}
