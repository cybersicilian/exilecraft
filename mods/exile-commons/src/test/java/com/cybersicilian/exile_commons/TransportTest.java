package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Route;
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

    /**
     * Ian, 2026-12-03: a realm's towns are joined on the way to its capital. A realm road opens past any reach, the
     * town nearer the capital builds it, and once a road it carries trade the whole way.
     */
    @Test
    void aRealmRoadOpensPastReachAndCarriesOnceItIsARoad() {
        UUID seat = UUID.randomUUID(), village = UUID.randomUUID();
        assertNull(Transport.open(seat, village, 1500, ends(Tier.VILLAGE, 0, false)), "1,800 blocks is past any road");
        Transport.Link link = Transport.trunk(seat, village, 1500);
        assertEquals(seat, link.a, "the town nearer the capital lays it, from its end");
        assertEquals(1800, link.length);
        assertTrue(link.trunk);
        assertFalse(link.inRange(), "a worn trail that long carries nothing");
        assertEquals(Kind.TRAIL, Transport.best(link, ends(Tier.HAMLET, 0, false)), "a hamlet still can't lay a road");
        assertEquals(Kind.ROAD, Transport.best(link, ends(Tier.VILLAGE, 0, false)));
        Market market = new Market(0);
        market.addStock("stone", 10_000);
        for (int day = 0; day < 40 && link.built != Kind.ROAD; day++) Transport.day(link, ends(Tier.VILLAGE, 0, false), 2, market);
        assertEquals(Kind.ROAD, link.built);
        assertTrue(link.inRange(), "the realm's road carries the whole way");
        assertTrue(Transport.deliver(link, 10) > 0);
    }

    /** A realm road the realm stops wanting is dropped only if nothing was done on it and reach can't keep it. */
    @Test
    void anUnwantedRealmRoadIsDroppedOnlyIfNothingWasDoneOnIt() {
        Transport.Ends villages = ends(Tier.VILLAGE, 0, false);
        Transport.Link far = Transport.trunk(UUID.randomUUID(), UUID.randomUUID(), 1500);
        assertFalse(Transport.idle(far, villages), "still a realm road");
        far.trunk = false;
        assertTrue(Transport.idle(far, villages), "too far to open by reach, and never begun");
        far.owed = 3;
        assertFalse(Transport.idle(far, villages), "the towns still have a tab");
        far.owed = 0;
        far.building = Kind.ROAD;
        assertFalse(Transport.idle(far, villages), "a road under way is finished");

        Transport.Link near = Transport.trunk(UUID.randomUUID(), UUID.randomUUID(), 300);
        near.trunk = false;
        assertFalse(Transport.idle(near, villages), "near enough to keep by reach");
    }

    /**
     * #1950: a realm road whose route crosses open sea is a sea lane. Its builders stop, no stone is laid over the
     * water, and boats carry it once both towns could lay a road, with no dock at either end, so an island town stays
     * joined to its realm.
     */
    @Test
    void aRealmRoadToAnIslandIsASeaLaneThatBoatsCarry() {
        UUID seat = UUID.randomUUID(), island = UUID.randomUUID();
        Transport.Ends villages = ends(Tier.VILLAGE, 0, false);
        Transport.Link link = Transport.trunk(seat, island, 900);
        Transport.plan(link, villages);
        assertEquals(Kind.ROAD, link.building, "planned as a road until its route is read");
        link.sea = true; // RoadWorks read the route: it crosses the sea
        link.surveyed = true;
        Market market = new Market(0);
        market.addStock("stone", 10_000);
        for (int day = 0; day < 60; day++) {
            assertEquals(0, Transport.day(link, villages, 2, market), 1e-9, "nothing is laid over the sea");
        }
        assertNull(link.building);
        assertEquals(Kind.RIVER, link.built, "boats, docks or no");
        assertEquals(10_000, market.stock("stone"), 1e-9);
        assertTrue(link.inRange(), "the island stays joined to its realm");
        assertTrue(Transport.deliver(link, 10) > 0);
    }

    /** A sea lane never takes a road or rails; hamlets row it within a trail's reach; a player's charted road counts. */
    @Test
    void aSeaLaneTakesNoRoadOrRailsButAChartedRoadCounts() {
        Transport.Link lane = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 300);
        lane.sea = true;
        assertEquals(Kind.TRAIL, Transport.best(lane, ends(Tier.HAMLET, 0, false)), "too small for boats");
        assertTrue(lane.inRange(), "rowed across within a trail's reach");
        assertEquals(Kind.RIVER, Transport.best(lane, ends(Tier.CITY, 5, false, "train_station")), "no rails over water");

        Transport.Link finished = new Transport.Link(UUID.randomUUID(), UUID.randomUUID(), 600);
        finished.built = Kind.ROAD; // finished before its route was read for the sea
        finished.sea = true;
        Transport.plan(finished, ends(Tier.VILLAGE, 0, false));
        assertEquals(Kind.RIVER, finished.built, "a sea lane from then on");

        Transport.charted(lane, com.cybersicilian.exile_commons.town.Route.straight(0, 0, 250, 0));
        assertFalse(lane.sea, "the player's road is on the ground");
        assertEquals(Kind.ROAD, lane.built);
        assertEquals(Kind.ROAD, Transport.best(lane, ends(Tier.VILLAGE, 0, false)));
    }

    // Trade along links (cargo shared, losses, prices, tolls) is tested in TownTradeTest (#1422).

    /** #2206: the ground's climbs lengthen the way, unread heights are skipped, and a route over the snow line is a pass. */
    @Test
    void reliefCountsTheClimbsAndTheSnowLine() {
        Route route = Route.straight(0, 0, 48, 0); // nine points, six blocks apart
        int[] flat = new int[route.size()];
        java.util.Arrays.fill(flat, 70);
        assertEquals(Transport.Relief.FLAT, Transport.relief(route, flat));
        int[] hills = new int[route.size()];
        for (int i = 0; i < hills.length; i++) hills[i] = i % 2 == 0 ? 70 : 71; // one up or down every six blocks
        Transport.Relief hilly = Transport.relief(route, hills);
        assertEquals(1 + Transport.CLIMB_COST / 6, hilly.terrain(), 1e-9);
        assertFalse(hilly.pass());
        hills[4] = Transport.Link.NO_HEIGHT;
        assertEquals(1 + Transport.CLIMB_COST / 6, Transport.relief(route, hills).terrain(), 1e-9, "unread skipped");
        int[] cliff = flat.clone();
        cliff[4] = Transport.SNOW_LINE + 40;
        Transport.Relief alp = Transport.relief(route, cliff);
        assertEquals(Transport.TERRAIN_MAX, alp.terrain(), 1e-9);
        assertTrue(alp.pass());
        assertEquals(Transport.Relief.FLAT, Transport.relief(route, new int[2]), "heights for another route");
    }
}
