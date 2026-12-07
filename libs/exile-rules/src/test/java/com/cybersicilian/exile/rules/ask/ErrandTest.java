package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Errands from shortages (#2279): Millénaire's step form compiled into asks, paid from the giver's purse. */
class ErrandTest {
    static final UUID GIVER = new UUID(1, 2), TOWN = new UUID(3, 4), NEAR = new UUID(5, 6);

    static Errand.Template template(Ask.Kind kind, Errand.Binding to, int minRegard, List<String> forbids) {
        return new Errand.Template("t", kind, to, 3, 2.0, 0.6, minRegard, 1.25, 5, 3, List.of(), forbids,
                List.of("helped"), List.of("let_down"));
    }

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
                null, 1000, 7, Set.of(), 0).orElseThrow();
        assertEquals(3, e.ask().amount());                     // two days of 1.5 a day
        assertEquals(8, e.ask().due());                        // posted day 6, stands days 6 to 8
        assertEquals(38, e.pay());                             // 30 copper of goods at 1.25
        assertEquals(5, Errand.compile(template(Ask.Kind.DELIVERY, Errand.Binding.GIVER, 0, List.of()), GRAIN, GIVER,
                TOWN, null, 5, 7, Set.of(), 0).orElseThrow().pay(), "never more than the giver holds");
    }

    @Test
    void errandsNeedANearbyTownAndOpenTerms() {
        Errand.Template fetch = template(Ask.Kind.ERRAND, Errand.Binding.NEARBY_TOWN, 10, List.of("let_down"));
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, null, 100, 7, Set.of(), 20).isEmpty(), "nowhere to send");
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 100, 7, Set.of(), 5).isEmpty(), "regard too low");
        assertTrue(Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 100, 7, Set.of("let_down"), 20).isEmpty(), "forbidden tag");
        assertEquals(NEAR, Errand.compile(fetch, GRAIN, GIVER, TOWN, NEAR, 100, 7, Set.of(), 20).orElseThrow().from());
    }

    @Test
    void onlyDeliveriesAndErrands() {
        assertThrows(IllegalArgumentException.class, () -> template(Ask.Kind.BOUNTY, Errand.Binding.GIVER, 0, List.of()));
    }

    @Test
    void idStaysThroughTheStand() {
        assertEquals(6, Errand.posted(6, 3));
        assertEquals(6, Errand.posted(8, 3));
        assertEquals(9, Errand.posted(9, 3));
    }
}
