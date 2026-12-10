package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Errands from shortages and pests (#2279): Millénaire's step form compiled into rated asks, paid from the giver's purse. */
class ErrandTest {
    static final UUID GIVER = new UUID(1, 2), TOWN = new UUID(3, 4), NEAR = new UUID(5, 6);

    static Errand.Template template(Ask.Kind kind, Errand.Binding to, int minRegard, List<String> forbids) {
        return new Errand.Template("t", kind, to, 3, 2.0, 0.6, minRegard, 1.25, 5, 3, List.of(), forbids,
                List.of("helped"), List.of("let_down"), null);
    }

    static final Stars.Table STARS = Stars.Table.DEFAULT;

    static final Errand.Shortage GRAIN = new Errand.Shortage("grain", 0.2, 1.5, 10);

    @Test
    void worstShortagesFirstAndOnlyRealOnes() {
        List<Errand.Shortage> all = List.of(new Errand.Shortage("tools", 0.5, 1, 40), GRAIN,
                new Errand.Shortage("cloth", 0.9, 1, 10), new Errand.Shortage("salt", 0.1, 0, 5));
        List<Errand.Shortage> worst = Errand.worst(all, 0.6);
        assertEquals(List.of("grain", "tools"), worst.stream().map(Errand.Shortage::good).toList());
    }

    @Test
    void compilesADeliveryPaidFromThePurse() {
        Errand e = Errand.compile(template(Ask.Kind.DELIVERY, Errand.Binding.GIVER, 0, List.of()), GRAIN, GIVER, TOWN,
                null, 0, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(3, e.ask().amount());                     // two days of 1.5 a day
        assertEquals(8, e.ask().due());                        // posted day 6, stands days 6 to 8
        assertEquals(1, e.stars(), "a small bring at the giver's door");
        assertEquals(38, e.pay());                             // 30 copper of goods at 1.25, one star pays as is
        assertEquals(5, e.regard());
        assertEquals(0, e.gift());
        assertEquals(5, Errand.compile(template(Ask.Kind.DELIVERY, Errand.Binding.GIVER, 0, List.of()), GRAIN, GIVER,
                TOWN, null, 0, 5, 7, Set.of(), 0, STARS).orElseThrow().pay(), "never more than the giver holds");
    }

    @Test
    void errandsNeedANearbyTownAndOpenTerms() {
        Errand.Template fetch = template(Ask.Kind.ERRAND, Errand.Binding.NEARBY_TOWN, 10, List.of("let_down"));
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, null, 0, 100, 7, Set.of(), 20, STARS).isEmpty(), "nowhere to send");
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 600, 100, 7, Set.of(), 5, STARS).isEmpty(), "regard too low");
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 600, 100, 7, Set.of("let_down"), 20, STARS).isEmpty(),
                "forbidden tag");
        Errand e = Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 600, 100, 7, Set.of(), 20, STARS).orElseThrow();
        assertEquals(NEAR, e.from());
        assertEquals(3, e.stars(), "a fetch (1) from a town past 256 blocks (1)");
    }

    @Test
    void moreStarsPayMoreAndGiveGoods() {
        Errand.Template haul = new Errand.Template("haul", Ask.Kind.ERRAND, Errand.Binding.NEARBY_TOWN, 2, 40, 0.6, 0, 1.0,
                4, 3, List.of(), List.of(), List.of(), List.of(), null);
        // 60 units at 10 = 600 copper: fetch 1 + far 2 + worth 2 + rush 1 = 6 points, held to five stars
        Errand e = Errand.compile(haul, GRAIN, GIVER, TOWN, NEAR, 1500, 10_000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(5, e.stars());
        assertEquals(1200, e.pay());                           // 600 x 2.0
        assertEquals(12, e.regard());                          // 4 x 3
        assertEquals(900, e.gift());                           // 600 x 1.5 in the giver's own goods
        assertEquals(2, e.townRegard());
    }

    @Test
    void huntsAreHeadsAtABountyNearTheGiver() {
        Errand.Template hunt = new Errand.Template("pests", Ask.Kind.HUNT, Errand.Binding.GIVER, 4, 0, 1, 0, 1.0, 4, 2,
                List.of(), List.of(), List.of(), List.of(), new Errand.Hunt(12, 8));
        Errand e = Errand.compileHunt(hunt, "minecraft:zombie", GIVER, TOWN, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(Ask.Kind.HUNT, e.ask().kind());
        assertEquals("minecraft:zombie", e.ask().want());
        assertEquals(12, e.ask().amount());
        assertEquals(2, e.stars(), "a hunt (1), 96 copper of heads");
        assertEquals(115, e.pay());                            // 96 x 1.2
        assertTrue(Errand.compile(hunt, GRAIN, GIVER, TOWN, null, 0, 1000, 7, Set.of(), 0, STARS).isEmpty(),
                "a hunt form asks for no goods");
        assertThrows(IllegalArgumentException.class, () -> new Errand.Template("x", Ask.Kind.HUNT, Errand.Binding.GIVER, 4,
                0, 1, 0, 1, 1, 1, List.of(), List.of(), List.of(), List.of(), null), "a hunt needs its heads");
    }

    @Test
    void clearsAreAtAPlaceAndHighStarsCarryALead() {
        Errand.Template clear = new Errand.Template("clear", Ask.Kind.CLEAR, Errand.Binding.PLACE, 10, 0, 1, 0, 1.0, 8, 4,
                List.of(), List.of(), List.of(), List.of(), new Errand.Hunt(1, 160));
        Errand.Place camp = new Errand.Place("lair:x", "lair", "Hrolf's camp", "minecraft:overworld", 900, 0);
        Errand near = Errand.compilePlace(clear, camp, GIVER, TOWN, 200, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals("lair:x", near.ask().want());
        assertEquals(4, near.stars(), "a clear (2) worth 160 (1)");
        assertEquals("delve:3", near.withLead("delve:3").lead());
        Errand far = Errand.compilePlace(clear, camp, GIVER, TOWN, 1200, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(5, far.stars(), "and two travel points past 1024");
        Errand small = Errand.compile(template(Ask.Kind.DELIVERY, Errand.Binding.GIVER, 0, List.of()), GRAIN, GIVER, TOWN,
                null, 0, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(null, small.withLead("delve:3").lead(), "a one-star bring points nowhere");
        assertThrows(IllegalArgumentException.class, () -> new Errand.Template("x", Ask.Kind.CLEAR, Errand.Binding.GIVER,
                4, 0, 1, 0, 1, 1, 1, List.of(), List.of(), List.of(), List.of(), new Errand.Hunt(1, 1)), "a clear is at a place");
    }

    @Test
    void aCarryGoesToANamedPersonInAnotherTown() {
        Errand.Template carry = new Errand.Template("carry", Ask.Kind.DELIVERY, Errand.Binding.PERSON, 5, 2.0, 0.6, 0, 1.2,
                5, 3, List.of(), List.of(), List.of(), List.of(), null);
        UUID baker = new UUID(9, 9);
        Errand e = Errand.compileCarry(carry, GRAIN, GIVER, TOWN, NEAR, baker, 600, 1000, 7, Set.of(), 0, STARS).orElseThrow();
        assertEquals(NEAR, e.from());
        assertEquals(baker, e.to());
        assertEquals(2, e.stars(), "a delivery past 256 blocks");
        assertTrue(Errand.compile(carry, GRAIN, GIVER, TOWN, NEAR, 600, 1000, 7, Set.of(), 0, STARS).isEmpty(),
                "a carry form makes no plain delivery");
    }

    @Test
    void onlyDeliveriesErrandsAndHunts() {
        assertThrows(IllegalArgumentException.class, () -> template(Ask.Kind.BOUNTY, Errand.Binding.GIVER, 0, List.of()));
    }

    @Test
    void seasonalFormsAskTheirGoodsInTheirMonths() {
        Errand.Template seed = new Errand.Template("seed", Ask.Kind.DELIVERY, Errand.Binding.GIVER, 7, 4, 1.01, 0, 1.2, 3,
                1, List.of(), List.of(), List.of(), List.of(), null, List.of("thaw"), List.of("grain"));
        assertTrue(seed.inMonth("thaw"));
        assertFalse(seed.inMonth("sowing"));
        assertFalse(seed.inMonth(null), "a seasonal form waits while the month is unknown");
        assertTrue(template(Ask.Kind.DELIVERY, Errand.Binding.GIVER, 0, List.of()).inMonth(null), "all-year forms always");
        List<Errand.Shortage> all = List.of(new Errand.Shortage("tools", 0.1, 1, 40), new Errand.Shortage("grain", 1.0, 2, 5));
        assertEquals(List.of("grain"), seed.lacking(all).stream().map(Errand.Shortage::good).toList(),
                "stocks up on its own good even when the last day was met");
        assertThrows(IllegalArgumentException.class, () -> new Errand.Template("x", Ask.Kind.HUNT, Errand.Binding.GIVER, 4,
                0, 1, 0, 1.0, 4, 2, List.of(), List.of(), List.of(), List.of(), new Errand.Hunt(3, 5), List.of(),
                List.of("grain")));
    }

    @Test
    void idStaysThroughTheStand() {
        assertEquals(6, Errand.posted(6, 3));
        assertEquals(6, Errand.posted(8, 3));
        assertEquals(9, Errand.posted(9, 3));
    }
}
