package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Transport.Kind;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransportTest {
    private static Transport.Ends ends(Tier tier, int act, boolean river, String... features) {
        return new Transport.Ends(tier, Set.of(features), tier, Set.of(features), act, river);
    }

    @Test
    void techAndTerrainPickTheKind() {
        Transport.Link link = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 600);
        assertEquals(Kind.TRAIL, Transport.best(link, ends(Tier.HAMLET, 0, false)));
        assertEquals(Kind.ROAD, Transport.best(link, ends(Tier.VILLAGE, 0, false)));
        assertEquals(Kind.ROAD, Transport.best(link, ends(Tier.VILLAGE, 0, true)), "no docks, no boats");
        assertEquals(Kind.RIVER, Transport.best(link, ends(Tier.VILLAGE, 0, true, "dock")));
        assertEquals(Kind.RIVER, Transport.best(link, ends(Tier.TOWN, 3, true, "dock")));
        assertEquals(Kind.ROAD, Transport.best(link, ends(Tier.TOWN, 3, false)), "towns lay no rails (Ian, 1 Dec)");
        assertEquals(Kind.ROAD, Transport.best(link, ends(Tier.CITY, 5, false)), "trains need stations");
        assertEquals(Kind.TRAIN, Transport.best(link, ends(Tier.CITY, 5, false, "train_station")));
        // The weaker town limits the link.
        Transport.Ends mixed = new Transport.Ends(Tier.CITY, Set.of(), Tier.HAMLET, Set.of(), 8, false);
        assertEquals(Kind.TRAIL, Transport.best(link, mixed));
    }

    /** #171: links open only within reach of the best kind the towns could have, and a day plans and builds them. */
    @Test
    void linksOpenWithinReachAndADayBuildsThem() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertNull(Transport.open(a, b, 400, ends(Tier.HAMLET, 0, false)), "480 blocks of path is past a trail");
        Transport.Link link = Transport.open(a, b, 400, ends(Tier.VILLAGE, 0, false));
        assertNotNull(link, "a road would reach");
        assertEquals(480, link.length);
        assertEquals(Kind.TRAIL, link.built);
        assertFalse(link.inRange(), "nothing travels it until the road is laid");
        Market market = new Market(0);
        market.addStock("stone", 1000);
        double laid = 0;
        for (int day = 0; day < 40 && link.built != Kind.ROAD; day++) laid += Transport.day(link, ends(Tier.VILLAGE, 0, false), 1, market);
        assertEquals(Kind.ROAD, link.built);
        assertTrue(link.inRange());
        assertEquals(480, laid, 1e-6);
        assertEquals(0, Transport.day(link, ends(Tier.VILLAGE, 0, false), 0, market), "nothing left to build");
    }

    @Test
    void buildersLayARoadWithStoneAndItOpens() {
        Transport.Link link = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 100);
        assertFalse(new Transport.Link(link.a, link.b, 500).inRange(), "too far for a trail");
        Transport.plan(link, ends(Tier.VILLAGE, 0, false));
        assertEquals(Kind.ROAD, link.building);
        assertEquals(0, link.nextBlock());
        Market m = new Market(0);
        m.setStock("stone", 20); // enough for 40 blocks
        assertEquals(40, Transport.build(link, 2, 1.0, m), 1e-9);
        assertEquals(40, link.nextBlock());
        assertEquals(0, Transport.build(link, 2, 1.0, m), "out of stone, work stops");
        m.setStock("stone", 100);
        Transport.build(link, 2, 1.0, m);
        Transport.build(link, 2, 1.0, m);
        assertEquals(Kind.ROAD, link.built);
        assertNull(link.building);
        assertEquals(-1, link.nextBlock());
    }

    @Test
    void riversOpenAtOnceAndBetterLinksCarryMore() {
        Transport.Link link = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 900);
        assertEquals(0, Transport.deliver(link, 10), "a trail doesn't reach 900 blocks");
        Transport.plan(link, ends(Tier.VILLAGE, 0, true, "dock"));
        assertEquals(Kind.RIVER, link.built);
        assertNull(link.building);
        assertEquals(48 * 0.95, Transport.deliver(link, 1_000), 1e-9);
    }
    /** A road a player charts between two towns is the link's road from that day, and the builders stop. */
    @Test
    void aChartedRoadIsTheLinksRoad() {
        Transport.Link link = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 600);
        Transport.plan(link, ends(Tier.VILLAGE, 0, false));
        assertEquals(Kind.ROAD, link.building);
        com.cybersicilian.exile_commons.town.Route route = com.cybersicilian.exile_commons.town.Route.straight(0, 0, 500, 0);
        Transport.charted(link, route);
        assertEquals(Kind.ROAD, link.built);
        assertNull(link.building);
        assertTrue(link.charted);
        assertEquals(route.size(), link.paved.cardinality());
        assertTrue(link.inRange());
    }

    @Test
    void surplusFoodMovesAcrossAThreeHundredBlockLinkWithSharedCapacity() {
        Transport.Link link = Transport.open(UUID.randomUUID(), UUID.randomUUID(), 300,
                ends(Tier.HAMLET, 0, false));
        assertNotNull(link);
        Market source = new Market(0), destination = new Market(0);
        source.setStock("grain", 100);
        source.setStock("produce", 100);
        // a big destination, so its grain need alone outruns the trail's cargo (#29)
        double moved = Transport.trade(link, source, 2, destination, 50, CommodityRegistry.defaults());
        assertEquals(8 * 0.85, moved, 1e-9);
        assertEquals(92, source.stock("grain"), 1e-9);
        assertEquals(moved, destination.stock("grain"), 1e-9);
        assertEquals(0, destination.stock("produce"), 1e-9, "cargo capacity is shared");
    }

}
