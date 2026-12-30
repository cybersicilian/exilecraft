package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Coffer;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.trade.RegionalStaples;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Shipment;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Stall;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Transport.Kind;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Town-to-town trade along links and regional staples (docs/realms.md R3, #1422). */
class TownTradeTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final RegionalStaples.Land PLAINS = new RegionalStaples.Land(Set.of("c:is_plains", "c:is_savanna"), Set.of());
    private static final RegionalStaples.Land COAST = new RegionalStaples.Land(Set.of("c:is_ocean", "c:is_beach"), Set.of());

    @BeforeEach
    void steadyPrices() {
        Market.setPriceLevel(1.0);
    }

    private static Stall stall(Market market, int population) {
        return new Stall(UUID.randomUUID(), market, c -> Market.target(c, population, 0));
    }

    private static Transport.Link link(Stall a, Stall b, Kind kind) {
        Transport.Link link = new Transport.Link(a.id(), b.id(), 300);
        link.built = kind;
        return link;
    }

    private static long price(Stall s, String id) {
        Commodity c = GOODS.require(id);
        return s.market().price(c, s.target().applyAsDouble(c));
    }

    private static double stockOf(Stall a, Stall b, String id) {
        return a.market().stock(id) + b.market().stock(id);
    }

    @Test
    void landGivesTwoOrThreeCheapStaplesAndTheGoodsItCantMake() {
        RegionalStaples land = RegionalStaples.defaults();
        RegionalStaples.Staples plains = land.of(PLAINS, GOODS);
        assertEquals(List.of("grain", "wool", "produce"), plains.cheap());
        assertFalse(plains.canMake("fish"), "no water, no fish");
        assertFalse(plains.canMake("abyssal_goods"), "peoples' goods only come by trade");
        assertTrue(plains.canMake("tools"), "crafted wares come from trades, not land");

        RegionalStaples.Staples coast = land.of(COAST, GOODS);
        assertEquals(List.of("fish", "salt"), coast.cheap());
        assertFalse(coast.canMake("wool"));

        RegionalStaples.Staples mine = land.of(new RegionalStaples.Land(Set.of("c:is_hill"),
                Set.of("c:ores/iron", "c:ores/diamond")), GOODS);
        assertEquals(List.of("ore", "gems", "stone"), mine.cheap(), "the ore under it counts most");
        assertTrue(mine.canMake("gems"));

        RegionalStaples.Staples bare = land.of(new RegionalStaples.Land(Set.of(), Set.of()), GOODS);
        assertEquals(List.of("grain", "timber"), bare.cheap(), "any land gives at least two");
        assertEquals(plains, land.of(PLAINS, GOODS), "the same land gives the same staples");
    }

    @Test
    void tradeNarrowsThePriceGapsBetweenTownsWithDifferentStaples() {
        long[] without = run(false);
        long[] with = run(true);
        // {grain gap, salt gap} after 30 days
        assertTrue(without[0] >= 4 && without[1] >= 6, "apart, each town is short what the other makes cheaply");
        assertTrue(with[1] < without[1], "salt flows from the coast to the plains");
        assertTrue(with[0] < without[0], "grain flows from the plains to the coast");
        // the plains' spare grain (half a day of its own use) feeds the smaller coast town in full
        assertTrue(with[0] <= 1, "trade closes the grain gap: " + with[0] + " (apart: " + without[0] + ")");
    }

    /**
     * Thirty days of a plains town of 20 and a coast town of 8 on a road, each eating its own staples and using every
     * good; returns the coast-minus-plains grain price gap and the plains-minus-coast salt gap.
     */
    private static long[] run(boolean trade) {
        Stall plains = stall(new Market(20_000), 20);
        Stall coast = stall(new Market(20_000), 8);
        Transport.Link road = link(plains, coast, Kind.ROAD);
        RegionalStaples land = RegionalStaples.defaults();
        RegionalStaples.Staples plainsStaples = land.of(PLAINS, GOODS);
        RegionalStaples.Staples coastStaples = land.of(COAST, GOODS);
        for (int day = 0; day < 30; day++) {
            plainsStaples.gather(plains.market(), GOODS, 20);
            coastStaples.gather(coast.market(), GOODS, 8);
            for (Commodity c : GOODS.all()) {
                plains.market().addStock(c.id(), -c.dailyUse() * 20);
                coast.market().addStock(c.id(), -c.dailyUse() * 8);
            }
            if (trade) TownTrade.haul(road, plains, coast, GOODS, Terms.FREE);
        }
        return new long[] {price(coast, "grain") - price(plains, "grain"), price(plains, "salt") - price(coast, "salt")};
    }

    @Test
    void goodsAndCoinsAreConservedApartFromWhatTheRoadLoses() {
        Stall a = stall(new Market(5_000), 2);
        Stall b = stall(new Market(5_000), 50);
        a.market().setStock("grain", 100);
        b.market().setStock("timber", 200);
        Coffer keeper = new Coffer(0);
        Transport.Link trail = link(a, b, Kind.TRAIL);
        double grain = stockOf(a, b, "grain"), timber = stockOf(a, b, "timber");
        long coins = a.market().treasury() + b.market().treasury();

        List<Shipment> moved = TownTrade.haul(trail, a, b, GOODS, new Terms(1, keeper));
        assertFalse(moved.isEmpty());
        double lost = moved.stream().mapToDouble(s -> s.units() - s.received()).sum();
        assertEquals(grain + timber - lost, stockOf(a, b, "grain") + stockOf(a, b, "timber"), 1e-9);
        assertEquals(trail.built.loss * moved.stream().mapToInt(Shipment::units).sum(), lost, 1e-9);
        assertEquals(coins, a.market().treasury() + b.market().treasury() + keeper.treasury(), "no coin made or lost");
        for (Shipment s : moved) {
            Stall seller = s.from().equals(a.id()) ? a : b;
            assertNotEquals(s.from(), s.to());
            assertTrue(s.paid() > s.toll(), "the seller nets something on " + s.commodity());
            assertTrue(seller.market().stock(s.commodity()) >= seller.target().applyAsDouble(GOODS.require(s.commodity())),
                    "a town only sells what it has above target");
        }
    }

    @Test
    void cargoPerDayCapsWhatALinkCarriesInBothDirectionsTogether() {
        Stall a = stall(new Market(100_000), 30);
        Stall b = stall(new Market(100_000), 30);
        a.market().setStock("grain", 1_000);
        a.market().setStock("ore", 1_000);
        b.market().setStock("timber", 1_000);
        b.market().setStock("fish", 1_000);
        for (Kind kind : List.of(Kind.TRAIL, Kind.ROAD)) {
            List<Shipment> moved = TownTrade.haul(link(a, b, kind), a, b, GOODS, Terms.FREE);
            assertEquals((int) kind.cargoPerDay, moved.stream().mapToInt(Shipment::units).sum(), kind.name());
            assertTrue(moved.stream().anyMatch(s -> s.from().equals(a.id())), "a sells");
            assertTrue(moved.stream().anyMatch(s -> s.from().equals(b.id())), "b sells");
        }
        Transport.Link far = new Transport.Link(a.id(), b.id(), 5_000);
        assertTrue(TownTrade.haul(far, a, b, GOODS, Terms.FREE).isEmpty(), "out of range carries nothing");
    }

    @Test
    void aKeepLevelHoldsBackWhatTheRoadWouldTake() {
        // #1926: a keep level set from the post changes what the next day's haul sends
        Stall free = stall(new Market(5_000), 2);
        Stall hungry = stall(new Market(5_000), 50);
        free.market().setStock("grain", 100);
        int sentFree = sent(TownTrade.haul(link(free, hungry, Kind.ROAD), free, hungry, GOODS, Terms.FREE), free, "grain");
        assertTrue(sentFree > 0, "with no keep level the surplus goes");

        Market held = new Market(5_000);
        held.setStock("grain", 100);
        Stall keeper = new Stall(UUID.randomUUID(), held, c -> Market.target(c, 2, 0), c -> c.id().equals("grain") ? 95 : 0);
        Stall hungryToo = stall(new Market(5_000), 50);
        List<Shipment> moved = TownTrade.haul(link(keeper, hungryToo, Kind.ROAD), keeper, hungryToo, GOODS, Terms.FREE);
        int sentKept = sent(moved, keeper, "grain");
        assertTrue(sentKept < sentFree, "keeping 95 sends less: " + sentKept + " against " + sentFree);
        assertTrue(held.stock("grain") >= 95, "the keep level stays home");
    }

    private static int sent(List<Shipment> moved, Stall from, String good) {
        return moved.stream().filter(s -> s.from().equals(from.id()) && s.commodity().equals(good)).mapToInt(Shipment::units).sum();
    }

    @Test
    void theNextUnitShowsWhyAFreePassageWouldMatterWithoutMovingAnyGoods() {
        Stall a = stall(new Market(5_000), 2);
        Stall b = stall(new Market(5_000), 50);
        a.market().setStock("ingots", 100);
        Commodity c = GOODS.require("ingots");
        var route = link(a, b, Kind.TRAIL);
        double delivery = 1 - route.built.loss;
        Coffer keeper = new Coffer(0);
        var high = new Terms(10_000, keeper);
        var blocked = TownTrade.quote(c, a, b, delivery, high);
        assertEquals(TownTrade.Barrier.TOLL, blocked.barrier());
        var free = TownTrade.quote(c, a, b, delivery, Terms.FREE);
        assertTrue(free.possible());
        assertEquals(free.price(), blocked.price());
        assertEquals(10_000_000, blocked.tollMilli());
        assertEquals(100, a.market().stock("ingots"));
        assertEquals(0, b.market().stock("ingots"));
        assertEquals(0, keeper.treasury());
        assertEquals(5_000, b.market().treasury());
        assertTrue(TownTrade.haul(route, a, b, GOODS, high).isEmpty());
        var sent = TownTrade.haul(route, a, b, GOODS, Terms.FREE);
        assertFalse(sent.isEmpty());
        assertEquals(c.id(), sent.getFirst().commodity());
    }

    @Test
    void aReleasedReserveIsDistinctFromCreditAndFromThePrice() {
        Stall a = stall(new Market(0), 2);
        Stall b = stall(new Market(0), 50);
        a.market().setStock("grain", 100);
        a.market().setStock("ingots", 100);
        Commodity food = GOODS.require("grain"), metal = GOODS.require("ingots");
        Stall held = new Stall(a.id(), a.market(), a.target(), c -> 100);
        assertEquals(TownTrade.Barrier.RESERVE, TownTrade.quote(food, held, b, 1, Terms.FREE).barrier());
        var q = TownTrade.quote(food, a, b, 1, Terms.FREE);
        assertTrue(q.possible() && q.credit());
        assertEquals(TownTrade.Barrier.FUNDS, TownTrade.quote(metal, a, b, 1, Terms.FREE).barrier());
        assertEquals(TownTrade.Barrier.PRICE, TownTrade.quote(food, a, b, 0, Terms.FREE).barrier());
        assertEquals(TownTrade.Barrier.CLOSED, TownTrade.quote(food, a, b, 1, Terms.CLOSED).barrier());
        b.market().setStock(food.id(), b.target().applyAsDouble(food));
        assertEquals(TownTrade.Barrier.FULL, TownTrade.quote(food, a, b, 1, Terms.FREE).barrier());
    }

    @Test
    void tollsGoToTheKeeperAndAHighTollStopsTrade() {
        Stall a = stall(new Market(5_000), 2);
        Stall b = stall(new Market(5_000), 50);
        a.market().setStock("ingots", 100);
        Coffer keeper = new Coffer(0);
        List<Shipment> moved = TownTrade.haul(link(a, b, Kind.TRAIL), a, b, GOODS, new Terms(5, keeper));
        int units = moved.stream().mapToInt(Shipment::units).sum();
        assertTrue(units > 0);
        assertEquals(5L * units, keeper.treasury());
        assertEquals(keeper.treasury(), moved.stream().mapToLong(Shipment::toll).sum());

        Coffer greedy = new Coffer(0);
        assertTrue(TownTrade.haul(link(a, b, Kind.TRAIL), a, b, GOODS, new Terms(10_000, greedy)).isEmpty(),
                "a toll above the gap leaves goods at home");
        assertEquals(0, greedy.treasury());
        assertThrows(IllegalArgumentException.class, () -> new Terms(3, null), "a toll needs a keeper");
    }

    @Test
    void neighboursWithEmptyTreasuriesStillFeedEachOtherOnTheTab() {
        // every town starts with treasury 0 (SettlementData.found): a fresh world's towns must still trade food
        Stall a = stall(new Market(0), 2);
        Stall b = stall(new Market(0), 50);
        a.market().setStock("grain", 100);
        a.market().setStock("ingots", 100);
        Transport.Link road = link(a, b, Kind.ROAD);
        List<Shipment> moved = TownTrade.haul(road, a, b, GOODS, Terms.FREE);
        double grain = moved.stream().filter(s -> s.commodity().equals("grain")).mapToDouble(Shipment::received).sum();
        assertTrue(grain > 0, "grain reaches the short town with no coins on either side");
        assertTrue(moved.stream().noneMatch(s -> s.commodity().equals("ingots")), "only food and staples go on credit");
        long owed = moved.stream().mapToLong(Shipment::owed).sum();
        assertEquals(moved.stream().mapToLong(Shipment::paid).sum(), owed, "nothing was paid in coin");
        assertEquals(owed, road.owed, "b owes a for all of it");
        assertEquals(0, a.market().treasury() + b.market().treasury(), "no coin made");

        // b earns coins later and pays the tab down before it trades again
        b.market().addTreasury(owed / 2);
        a.market().setStock("grain", 0);
        TownTrade.haul(road, a, b, GOODS, Terms.FREE);
        assertEquals(owed / 2, a.market().treasury());
        assertEquals(0, b.market().treasury());
        assertEquals(owed - owed / 2, road.owed);
    }

    @Test
    void theTabFollowsTheLinksEndsWhicheverWayRoundTheStallsArePassed() {
        Stall a = stall(new Market(0), 50);
        Stall b = stall(new Market(0), 2);
        b.market().setStock("grain", 100);
        Transport.Link road = link(a, b, Kind.ROAD);
        TownTrade.haul(road, b, a, GOODS, Terms.FREE);
        assertTrue(road.owed < 0, "a, the link's first end, owes b");
        a.market().addTreasury(-road.owed);
        long debt = -road.owed;
        TownTrade.haul(road, a, b, GOODS, Terms.FREE);
        assertTrue(b.market().treasury() >= debt, "b was paid");
    }

    @Test
    void emeraldsAreNeverAGood() throws Exception {
        // README rule 8: no trade, shop or price takes or gives emeralds
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/data/exile_commons/tags/item/commodities"))) {
            for (Path f : files.toList()) {
                String text = Files.readString(f);
                assertFalse(text.contains("emerald") || text.contains("\"#c:gems\""), f + " takes emeralds");
            }
        }
        RegionalStaples.Staples emeraldHill = RegionalStaples.defaults()
                .of(new RegionalStaples.Land(Set.of(), Set.of("c:ores/emerald")), GOODS);
        assertFalse(emeraldHill.cheap().contains("gems"), "emerald ore is no source of gems");
    }
}
