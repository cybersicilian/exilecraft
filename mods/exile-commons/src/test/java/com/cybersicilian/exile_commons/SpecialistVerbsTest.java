package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.resident.verbs.VerbRules;
import com.cybersicilian.exile_commons.resident.verbs.VerbRules.Candidate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpecialistVerbsTest {
    private static final List<Candidate> OPEN = List.of(
            new Candidate("smelt_bronze", 1, 2), new Candidate("first_camp", 0, 3),
            new Candidate("find_water", 0, 1), new Candidate("ring_bell", 1, 0));

    @Test
    void wayfinderNamesThePinnedLeadWhileItIsOpen() {
        assertEquals(Optional.of("ring_bell"), VerbRules.nextLead(OPEN, "ring_bell"));
    }

    @Test
    void wayfinderElseNamesTheEarliestByActThenOrder() {
        assertEquals(Optional.of("find_water"), VerbRules.nextLead(OPEN, null));
        assertEquals(Optional.of("find_water"), VerbRules.nextLead(OPEN, "closed_already"));
        assertEquals(Optional.empty(), VerbRules.nextLead(List.of(), "x"));
    }

    @Test
    void menderChargesByHealthAndSickness() {
        assertEquals(10, VerbRules.mendFee(4.2, 0, 2));
        assertEquals(10 + 20, VerbRules.mendFee(4.2, 1, 2));
        assertEquals(1, VerbRules.mendFee(0, 0, 2));
    }

    @Test
    void anglerWantsOneFishAllDayAndNotYesterdays() {
        for (long day = -30; day < 400; day++) {
            int today = VerbRules.fishOfDay(42L, day, 7);
            assertEquals(today, VerbRules.fishOfDay(42L, day, 7));
            assertNotEquals(VerbRules.fishOfDay(42L, day - 1, 7), today, "day " + day);
            assertTrue(today >= 0 && today < 7);
        }
        java.util.Set<Integer> week = new java.util.HashSet<>();
        for (long day = 70; day < 77; day++) week.add(VerbRules.fishOfDay(42L, day, 7)); // a whole cycle: each fish once
        assertEquals(7, week.size());
        assertEquals(0, VerbRules.fishOfDay(42L, 5, 1));
        assertEquals(-1, VerbRules.fishOfDay(42L, 5, 0));
    }

    @Test
    void herbalistReadsFourBandsOfAir() {
        assertEquals(VerbRules.Air.CLEAN, VerbRules.air(0));
        assertEquals(VerbRules.Air.HAZY, VerbRules.air(0.2));
        assertEquals(VerbRules.Air.SOURING, VerbRules.air(0.5));
        assertEquals(VerbRules.Air.CHOKED, VerbRules.air(1));
    }
}
