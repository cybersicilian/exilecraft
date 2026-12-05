package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.trade.CoachFares;
import com.cybersicilian.exile_commons.economy.trade.CoachFares.Trip;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Transport.Kind;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

/** Coaches between towns (#2330): the shortest open road, shut roads dropped, tolled borders added to the fare. */
class CoachFaresTest {
    private static final BiFunction<UUID, UUID, Terms> FREE = (from, to) -> Terms.FREE;
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

    private static Transport.Link road(UUID from, UUID to, int length) {
        Transport.Link l = new Transport.Link(from, to, length);
        l.built = Kind.ROAD;
        l.route = Route.straight(0, 0, length, 0);
        return l;
    }

    private static Trip to(List<Trip> trips, UUID town) {
        return trips.stream().filter(t -> t.town().equals(town)).findFirst().orElseThrow();
    }

    @Test
    void aFareIsACopperPerSixteenBlocksAndAtLeastEight() {
        assertEquals(10, CoachFares.fare(160));
        assertEquals(8, CoachFares.fare(64), "the least a ride costs");
    }

    @Test
    void onFreeRoadsEveryTownTheRoadsReachIsListedNearestFirst() {
        Transport.Link ab = road(a, b, 160), bc = road(b, c, 320);
        List<Trip> trips = CoachFares.trips(List.of(ab, bc), a, FREE);
        assertEquals(List.of(b, c), trips.stream().map(Trip::town).toList());
        Trip far = to(trips, c);
        assertEquals(480, far.blocks());
        assertEquals(30, far.price(), "no tolls: the fare alone");
        assertSame(bc, far.last(), "the rider steps down at the end of the road the coach arrives by");
    }

    @Test
    void aShutRoadDropsOutAndTheCoachGoesRoundIfItCan() {
        Transport.Link ab = road(a, b, 160), bc = road(b, c, 320);
        BiFunction<UUID, UUID, Terms> war = (from, to) ->
                from.equals(b) && to.equals(c) || from.equals(c) && to.equals(b) ? Terms.CLOSED : Terms.FREE;
        assertEquals(List.of(b), CoachFares.trips(List.of(ab, bc), a, war).stream().map(Trip::town).toList(),
                "a war between b and c shuts the road");
        Transport.Link ac = road(a, c, 800);
        Trip round = to(CoachFares.trips(List.of(ab, bc, ac), a, war), c);
        assertEquals(800, round.blocks(), "the long way, which no war shuts");
        assertSame(ac, round.last());
    }

    @Test
    void eachWayHasItsOwnLaw() {
        Transport.Link ab = road(a, b, 160);
        BiFunction<UUID, UUID, Terms> embargo = (from, to) -> to.equals(a) ? Terms.CLOSED : Terms.FREE;
        assertEquals(1, CoachFares.trips(List.of(ab), a, embargo).size(), "out of a is open");
        assertTrue(CoachFares.trips(List.of(ab), b, embargo).isEmpty(), "into a is shut");
    }

    @Test
    void aTolledBorderAddsItsTollToTheFareForItsKeeper() {
        Transport.Link ab = road(a, b, 160), bc = road(b, c, 320);
        Market customs = new Market(0);
        BiFunction<UUID, UUID, Terms> tolled = (from, to) ->
                to.equals(c) ? new Terms(true, 0, 100, customs) : Terms.FREE;
        List<Trip> trips = CoachFares.trips(List.of(ab, bc), a, tolled);
        assertEquals(0, to(trips, b).toll(), "no border before b");
        Trip far = to(trips, c);
        assertEquals(30, far.fare());
        assertEquals(1, far.tolls().size());
        assertSame(customs, far.tolls().get(0).keeper(), "kept where the goods' toll is kept");
        assertEquals(3, far.toll(), "a tenth of the fare");
        assertEquals(33, far.price(), "shown on the board as one price");
        assertEquals(1, CoachFares.toll(new Terms(true, 0, 25, customs), 30), "rounded up: a crossing pays");
        assertEquals(0, CoachFares.toll(Terms.CLOSED, 30));
    }

    @Test
    void coachesRunOnBuiltAndChartedRoadsNeverTrailsOrSeaLanes() {
        Transport.Link l = road(a, b, 160);
        assertTrue(CoachFares.runs(l));
        l.built = Kind.TRAIL;
        assertFalse(CoachFares.runs(l), "a worn trail");
        l.charted = true;
        assertTrue(CoachFares.runs(l), "a road a player charted is on the ground, whatever the link is reckoned as");
        l.built = Kind.RIVER;
        assertTrue(CoachFares.runs(l), "a charted road stays when the towns run boats too");
        l.sea = true;
        assertFalse(CoachFares.runs(l), "a sea lane");
        l.sea = false;
        l.route = null;
        assertFalse(CoachFares.runs(l), "nowhere to step down");
    }
}
