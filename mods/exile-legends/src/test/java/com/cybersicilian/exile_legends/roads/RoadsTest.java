package com.cybersicilian.exile_legends.roads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.town.Migration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RoadsTest {
    private static RoadPlanner.TownView town(String name, double x, int pop, double mood, int beds,
                                             Map<String, Double> surplus, Map<String, Long> price) {
        return new RoadPlanner.TownView(UUID.randomUUID(), name, "minecraft:overworld", x, 0, pop, mood, beds,
                surplus, price, 1000);
    }

    @Test
    void travelerMovesAlongTheLineAndArrives() {
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "A", "B", "d", 0, 0, 400, 0, 10.0, 2.0);
        assertEquals(0, t.x(10.0), 1e-9);
        assertEquals(200, t.x(11.0), 1e-9);
        assertFalse(t.due(11.9));
        assertTrue(t.due(12.0));
        assertEquals(0.5, t.fractionAt(200, 30), 1e-9);
    }

    @Test
    void syncFollowsTheWalkerButNeverBackwards() {
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "A", "B", "d", 0, 0, 400, 0, 0.0, 4.0);
        t.syncTo(0.75, 1.0); // walked fast while escorted
        assertEquals(0.75, t.progress(1.0), 1e-9);
        t.syncTo(0.1, 1.0); // pushed back down the road
        assertEquals(0.75, t.progress(1.0), 1e-9);
        assertTrue(t.due(2.0));
    }

    @Test
    void escortsNeedAMinuteAlongside() {
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, null, null, "A", "B", "d", 0, 0, 1, 1, 0, 1);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        t.walkedWith(a, 30);
        t.walkedWith(a, 30);
        t.walkedWith(b, 10);
        assertEquals(java.util.Set.of(a), t.escorts());
    }

    @Test
    void cargoGoesFromSurplusToShortageForBetterPrices() {
        RoadPlanner.TownView from = town("A", 0, 10, 60, 0,
                Map.of("grain", 30.0, "ore", 5.0, "timber", 20.0), Map.of("grain", 1L, "ore", 6L, "timber", 3L));
        RoadPlanner.TownView to = town("B", 300, 10, 60, 0,
                Map.of("grain", -10.0, "ore", -20.0, "timber", 5.0), Map.of("grain", 3L, "ore", 12L, "timber", 4L));
        Map<String, Integer> cargo = RoadPlanner.cargoFor(from, to, 12);
        assertEquals(List.of("ore", "grain"), new ArrayList<>(cargo.keySet()), "best margin first; timber isn't short");
        assertEquals(5, cargo.get("ore"));
        assertEquals(7, cargo.get("grain"), "capacity caps the rest");
    }

    @Test
    void thePlannerSendsNoOneOffPeddlersNow() {
        RoadPlanner.TownView a = town("A", 0, 10, 60, 0, Map.of("grain", 30.0), Map.of("grain", 1L));
        RoadPlanner.TownView b = town("B", 300, 10, 60, 0, Map.of("grain", -30.0), Map.of("grain", 3L));
        RoadPlanner.LinkView link = new RoadPlanner.LinkView(a.id(), b.id(), 300, "trail", 8);
        Random rng = new Random(1);
        for (int day = 0; day < 40; day++) {
            assertTrue(RoadPlanner.plan(day, List.of(a, b), List.of(link), List.of(), List.of(), new HashMap<>(), rng)
                    .stream().noneMatch(t -> t.role == Traveler.Role.PEDDLER), "merchants carry goods now");
        }
    }

    @Test
    void refugeesLeaveMiserableTownsForLinkedRoom() {
        RoadPlanner.TownView sad = town("Sad", 0, 12, 15, 0, Map.of(), Map.of());
        RoadPlanner.TownView full = town("Full", 100, 5, 70, 0, Map.of(), Map.of());
        RoadPlanner.TownView roomy = town("Roomy", 400, 5, 60, 2, Map.of(), Map.of());
        List<RoadPlanner.LinkView> links = List.of(new RoadPlanner.LinkView(sad.id(), full.id(), 100, "trail", 8),
                new RoadPlanner.LinkView(sad.id(), roomy.id(), 400, "road", 32));
        Map<UUID, Long> last = new HashMap<>();
        Random rng = new Random(3);
        List<Traveler> out = new ArrayList<>();
        for (int day = 0; day < 30 && out.isEmpty(); day++) {
            out.addAll(RoadPlanner.plan(day, List.of(sad, full, roomy), links, List.of(), List.of(), last, rng).stream()
                    .filter(t -> t.role == Traveler.Role.REFUGEE).toList());
        }
        assertEquals(1, out.size());
        assertEquals(roomy.id(), out.get(0).to);
        assertEquals(2, out.get(0).people, "three would go, but only two beds wait");
        assertTrue(last.containsKey(sad.id()));
    }

    /** #1720: a linked town with a bed, the best liked; with none, a rival's in road range; else nowhere. */
    @Test
    void whoWalksOutGoesToALinkedTownThenARivals() {
        Migration.Place from = new Migration.Place(UUID.randomUUID(), 0, 0, 40, 0);
        Migration.Place full = new Migration.Place(UUID.randomUUID(), 50, 0, 90, 0);
        Migration.Place linked = new Migration.Place(UUID.randomUUID(), 900, 0, 50, 1);
        Migration.Place dear = new Migration.Place(UUID.randomUUID(), 800, 0, 45, 1);
        Migration.Place rival = new Migration.Place(UUID.randomUUID(), 300, 0, 60, 2);
        Migration.Place neutral = new Migration.Place(UUID.randomUUID(), 200, 0, 95, 2);
        Migration.Ties ties = (a, b) -> b.equals(dear.id()) ? 20 : b.equals(rival.id()) ? -10 : 0;
        List<Migration.Place> all = List.of(full, linked, dear, rival, neutral);
        Set<UUID> links = Set.of(full.id(), linked.id(), dear.id());
        assertEquals(dear, RoadPlanner.walkOutTo(from, all, links, ties).orElseThrow(), "the one that stood by theirs");
        assertEquals(linked, RoadPlanner.walkOutTo(from, all, links, (a, b) -> 0).orElseThrow());
        assertEquals(rival, RoadPlanner.walkOutTo(from, all, Set.of(full.id()), ties).orElseThrow(), "no linked bed: a rival's");
        assertTrue(RoadPlanner.walkOutTo(from, List.of(full, neutral), Set.of(full.id()), ties).isEmpty());
    }

    @Test
    void pilgrimsPayByDistance() {
        assertEquals(60, RoadPlanner.guideFee(1000));
        assertEquals(5, RoadPlanner.guideFee(10));
    }

    /** A traveler on a town road walks the road's bends, not the straight line between the towns (1 Dec 2026). */
    @Test
    void travelersWalkTheRoadsBends() {
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(), "A", "B",
                "minecraft:overworld", 0, 0, 100, 100, 0, 1);
        assertEquals(50, t.x(0.5), 1e-9, "no road: the straight line");
        assertEquals(50, t.z(0.5), 1e-9);
        t.route = com.cybersicilian.exile_commons.town.Route.of(List.of(new int[] {0, 0}, new int[] {100, 0}, new int[] {100, 100}));
        assertEquals(100, t.x(0.5), 1e-9, "halfway is the bend");
        assertEquals(0, t.z(0.5), 1e-9);
        assertEquals(0.75, t.fractionAt(100, 50), 1e-9);
    }
}
