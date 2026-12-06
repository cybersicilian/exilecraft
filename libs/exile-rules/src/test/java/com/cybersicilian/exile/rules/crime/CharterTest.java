package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CharterTest {
    @Test
    void everyTemperButTheLawlessCountsTheftAndMurder() {
        for (Charter.Temper t : Charter.Temper.values()) {
            Charter c = Charter.of(t);
            boolean law = t != Charter.Temper.LAWLESS;
            assertEquals(law, c.counts(CrimeKind.THEFT), t.name());
            assertEquals(law, c.counts(CrimeKind.MURDER), t.name());
        }
    }

    @Test
    void aFreePortShrugsAtSmugglingAndALaxTownAtTrespass() {
        assertFalse(Charter.of(Charter.Temper.FREE_PORT).counts(CrimeKind.SMUGGLING));
        assertFalse(Charter.of(Charter.Temper.LAX).counts(CrimeKind.TRESPASS));
        assertTrue(Charter.of(Charter.Temper.FAIR).counts(CrimeKind.TRESPASS));
        assertTrue(Charter.of(Charter.Temper.STRICT).counts(CrimeKind.SMUGGLING));
    }

    @Test
    void aStrictTownWeighsMoreAndChargesMoreThanALaxOne() {
        Charter strict = Charter.of(Charter.Temper.STRICT), lax = Charter.of(Charter.Temper.LAX);
        for (CrimeKind k : CrimeKind.values()) assertTrue(strict.weight(k) >= lax.weight(k), k.name());
        assertTrue(strict.copperPerHeat() > lax.copperPerHeat());
        assertTrue(strict.jailSecondsPerHeat() > lax.jailSecondsPerHeat());
    }

    @Test
    void aKindLeftOutWeighsOneAndNegativeLawIsRefused() {
        Charter bare = new Charter(Charter.Temper.FAIR, Map.of(), 10, 0.5, 5);
        assertEquals(1.0, bare.weight(CrimeKind.ARSON));
        assertThrows(IllegalArgumentException.class, () -> new Charter(Charter.Temper.FAIR, Map.of(), -1, 0.5, 5));
    }

    @Test
    void theLawlessChargeNothing() {
        Charter none = Charter.of(Charter.Temper.LAWLESS);
        assertEquals(0, Heat.bounty(30, none));
        assertEquals(0, Heat.sentenceSeconds(30, none));
    }
}
