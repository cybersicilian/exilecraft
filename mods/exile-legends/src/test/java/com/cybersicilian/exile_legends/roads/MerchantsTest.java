package com.cybersicilian.exile_legends.roads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Travelling merchants: how many a network keeps, where they go next, what they can afford, and their stays. */
class MerchantsTest {
    private static RoadPlanner.TownView town(String name, double x, Map<String, Double> surplus, Map<String, Long> price) {
        return new RoadPlanner.TownView(UUID.randomUUID(), name, "minecraft:overworld", x, 0, 10, 60, 0, surplus, price, 1000);
    }

    private static RoadPlanner.LinkView link(RoadPlanner.TownView a, RoadPlanner.TownView b) {
        return new RoadPlanner.LinkView(a.id(), b.id(), Math.abs(a.x() - b.x()), "trail", 8);
    }

    private static Merchant at(RoadPlanner.TownView here, long purse) {
        Merchant m = new Merchant(UUID.randomUUID(), "Ada Marsh", here.dimension(), here.id(), here.name(), purse);
        m.reached(here.id(), here.name(), 0.5);
        return m;
    }

    @Test
    void aNetworkKeepsAMerchantForEveryTwoRoads() {
        assertEquals(0, MerchantRules.wanted(0));
        assertEquals(1, MerchantRules.wanted(1));
        assertEquals(2, MerchantRules.wanted(4));
        assertEquals(MerchantRules.MAX_MERCHANTS, MerchantRules.wanted(500));
    }

    @Test
    void goodwillBuysACappedDiscount() {
        assertEquals(0, MerchantRules.discount(0));
        assertEquals(0, MerchantRules.discount(-5));
        assertEquals(MerchantRules.DISCOUNT_PER_REGARD * 2, MerchantRules.discount(2), 1e-9);
        assertEquals(MerchantRules.MAX_DISCOUNT, MerchantRules.discount(10_000));
    }

    @Test
    void theyCarryGrainWhereItPaysAndPreferTownsTheyHaveNotSeen() {
        RoadPlanner.TownView here = town("Here", 0, Map.of("grain", 40.0), Map.of("grain", 2L));
        RoadPlanner.TownView dear = town("Dear", 200, Map.of("grain", -40.0), Map.of("grain", 6L));
        RoadPlanner.TownView flat = town("Flat", 200, Map.of("grain", 0.0), Map.of("grain", 2L));
        List<RoadPlanner.TownView> towns = List.of(here, dear, flat);
        List<RoadPlanner.LinkView> links = List.of(link(here, dear), link(here, flat));
        Merchant m = at(here, 1000);
        MerchantRules.Plan plan = MerchantRules.next(m, here, towns, links).orElseThrow();
        assertEquals("Dear", plan.to().name());
        assertTrue(plan.cargo().getOrDefault("grain", 0) > 0);
        assertTrue(plan.cost() <= m.purse);

        RoadPlanner.TownView dearer = town("Dearer", 400, Map.of("grain", -40.0), Map.of("grain", 9L));
        Merchant seen = at(here, 1000);
        seen.reached(dearer.id(), dearer.name(), 1);
        seen.reached(here.id(), here.name(), 2);
        MerchantRules.Plan round = MerchantRules.next(seen, here, List.of(here, dear, dearer),
                List.of(link(here, dear), link(here, dearer))).orElseThrow();
        assertEquals("Dear", round.to().name(), "a circuit goes round, not back to the town just left");
    }

    @Test
    void withNothingWorthCarryingTheyStillMoveOnToTheTownSeenLongestAgo() {
        RoadPlanner.TownView here = town("Here", 0, Map.of(), Map.of());
        RoadPlanner.TownView a = town("A", 100, Map.of(), Map.of());
        RoadPlanner.TownView b = town("B", 100, Map.of(), Map.of());
        Merchant m = at(here, 100);
        m.reached(a.id(), a.name(), 1);
        m.reached(here.id(), here.name(), 2);
        MerchantRules.Plan plan = MerchantRules.next(m, here, List.of(here, a, b), List.of(link(here, a), link(here, b)))
                .orElseThrow();
        assertEquals("B", plan.to().name());
        assertTrue(plan.cargo().isEmpty());
        assertTrue(MerchantRules.next(m, here, List.of(here), List.of()).isEmpty(), "no roads, nowhere to go");
    }

    /** A feast pulls a merchant off their round (#1181): the festive town first, even with grain paying elsewhere. */
    @Test
    void aFestivalDrawsAMerchant() {
        RoadPlanner.TownView here = town("Here", 0, Map.of("grain", 40.0), Map.of("grain", 2L));
        RoadPlanner.TownView dear = town("Dear", 200, Map.of("grain", -40.0), Map.of("grain", 6L));
        RoadPlanner.TownView feast = town("Feast", 200, Map.of("grain", 0.0), Map.of("grain", 2L));
        List<RoadPlanner.TownView> towns = List.of(here, dear, feast);
        List<RoadPlanner.LinkView> links = List.of(link(here, dear), link(here, feast));
        Merchant m = at(here, 1000);
        assertEquals("Dear", MerchantRules.next(m, here, towns, links).orElseThrow().to().name());
        assertEquals("Feast", MerchantRules.next(m, here, towns, links, MerchantRules.Law.FREE, feast.id()::equals)
                .orElseThrow().to().name());
        RoadPlanner.TownView far = town("Far", 900, Map.of(), Map.of());
        assertEquals("Dear", MerchantRules.next(m, here, towns, links, MerchantRules.Law.FREE, far.id()::equals)
                .orElseThrow().to().name(), "a feast off their roads doesn't pull them");
    }

    @Test
    void aLoadIsTrimmedToThePurse() {
        Map<String, Integer> load = MerchantRules.afford(Map.of("grain", 30), Map.of("grain", 5L), 52);
        assertEquals(10, load.get("grain"));
        assertTrue(MerchantRules.afford(Map.of("grain", 30), Map.of("grain", 5L), 4).isEmpty());
        assertEquals(4, MerchantRules.buyPrice(5));
        assertEquals(1, MerchantRules.buyPrice(0));
    }

    @Test
    void theyBuyWhatTheTownIsShortOfWorstFirst() {
        RoadPlanner.TownView t = town("T", 0, Map.of("grain", -3.0, "wool", -12.0, "salt", 5.0, "fish", -0.5), Map.of());
        assertEquals(List.of("wool", "grain"), MerchantRules.wants(t, 4));
    }

    @Test
    void aStayHoldsStillAtTheSquareAndMemoryIsShort() {
        UUID town = UUID.randomUUID();
        Traveler stay = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, town, town, "T", "T", "minecraft:overworld",
                5, 5, 5, 5, 10, 0.5);
        assertFalse(stay.isStay(), "one-off travelers are never stays");
        stay.merchant = UUID.randomUUID();
        assertTrue(stay.isStay());
        stay.syncTo(1.0, 10.1);
        assertFalse(stay.due(10.2), "a stay ends by the clock, not by a walker standing at its end");
        assertTrue(stay.due(10.5));

        Merchant m = new Merchant(UUID.randomUUID(), "N", "d", town, "T", 0);
        for (int i = 0; i < 6; i++) m.reached(UUID.randomUUID(), "x", i);
        assertEquals(Merchant.MEMORY, m.recent.size());
        assertEquals(6, m.trips);
        m.thank(town, 2);
        m.thank(town, 3);
        assertEquals(5, m.regard(town));
    }

    @Test
    void theyNeverTakeARoadTheLawShutsAndStayWhenEveryRoadIs() {
        RoadPlanner.TownView here = town("Here", 0, Map.of("grain", 40.0), Map.of("grain", 2L));
        RoadPlanner.TownView dear = town("Dear", 200, Map.of("grain", -40.0), Map.of("grain", 6L));
        RoadPlanner.TownView flat = town("Flat", 200, Map.of("grain", 0.0), Map.of("grain", 2L));
        List<RoadPlanner.TownView> towns = List.of(here, dear, flat);
        List<RoadPlanner.LinkView> links = List.of(link(here, dear), link(here, flat));
        MerchantRules.Law war = (from, to) -> to.equals(dear.id()) ? MerchantRules.Way.SHUT : MerchantRules.Way.FREE;
        MerchantRules.Plan plan = MerchantRules.next(at(here, 1000), here, towns, links, war).orElseThrow();
        assertEquals("Flat", plan.to().name(), "the dear town is across a shut border: they go elsewhere");
        assertTrue(MerchantRules.next(at(here, 1000), here, towns, links, (from, to) -> MerchantRules.Way.SHUT).isEmpty());
    }

    @Test
    void aTollIsWeighedAgainstTheGainAndPaidOnTheSalePrice() {
        assertEquals(12, MerchantRules.toll(Map.of("grain", 10), Map.of("grain", 10L), 120));
        assertEquals(1, MerchantRules.toll(Map.of("grain", 1), Map.of("grain", 2L), 2), "rounded up: a load pays");
        assertEquals(0, MerchantRules.toll(Map.of("grain", 30), Map.of("grain", 9L), 0));

        RoadPlanner.TownView here = town("Here", 0, Map.of("grain", 40.0), Map.of("grain", 5L));
        RoadPlanner.TownView near = town("Near", 200, Map.of("grain", -40.0), Map.of("grain", 6L));
        RoadPlanner.TownView far = town("Far", 200, Map.of("grain", -40.0), Map.of("grain", 7L));
        List<RoadPlanner.TownView> towns = List.of(here, near, far);
        List<RoadPlanner.LinkView> links = List.of(link(here, near), link(here, far));
        assertEquals("Far", MerchantRules.next(at(here, 1000), here, towns, links).orElseThrow().to().name());
        MerchantRules.Law tolled = (from, to) -> to.equals(far.id()) ? new MerchantRules.Way(true, 250) : MerchantRules.Way.FREE;
        assertEquals("Near", MerchantRules.next(at(here, 1000), here, towns, links, tolled).orElseThrow().to().name(),
                "a quarter of the price at the border eats the dearer town's margin");
    }
}
