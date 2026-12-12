package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.SeasonalGiants.Hemisphere;
import com.cybersicilian.exile.rules.SeasonalGiants.TownCandidate;
import com.cybersicilian.exile.rules.SeasonalGiants.Tracker;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SeasonalGiantsTest {
    @Test
    void detectsLocalWinterByHemisphereAndExcludesEquator() {
        double frostDay = Reckonings.FALL.monthIndex("frost") * 14.0 + 3.0; // north winter
        double hayingDay = Reckonings.FALL.monthIndex("haying") * 14.0 + 3.0; // north summer -> south winter

        assertEquals(Hemisphere.NORTH, SeasonalGiants.hemisphere(45.0));
        assertEquals(Hemisphere.SOUTH, SeasonalGiants.hemisphere(-45.0));

        assertTrue(SeasonalGiants.isWinterInHemisphere(frostDay, 45.0, Hemisphere.NORTH));
        assertFalse(SeasonalGiants.isWinterInHemisphere(frostDay, -45.0, Hemisphere.SOUTH));
        assertFalse(SeasonalGiants.isWinterInHemisphere(frostDay, 45.0, Hemisphere.SOUTH));

        assertTrue(SeasonalGiants.isWinterInHemisphere(hayingDay, -45.0, Hemisphere.SOUTH));
        assertFalse(SeasonalGiants.isWinterInHemisphere(hayingDay, 45.0, Hemisphere.NORTH));

        // Equator never experiences winter in either hemisphere.
        assertFalse(SeasonalGiants.isLocalWinter(frostDay, 0.0));
        assertFalse(SeasonalGiants.isLocalWinter(hayingDay, 0.0));
    }

    @Test
    void picksBiggestSettlementInRangeWithinActiveHemisphereWinter() {
        double northWinterDay = Reckonings.FALL.monthIndex("longnight") * 14.0 + 5.0;

        TownCandidate smallNear = new TownCandidate(UUID.randomUUID(), 60, 0, 6, 0, 50.0);
        TownCandidate bigInRange = new TownCandidate(UUID.randomUUID(), 200, 0, 18, 2, 55.0);
        TownCandidate hugeOutOfRange = new TownCandidate(UUID.randomUUID(), 900, 0, 40, 3, 60.0);
        TownCandidate hugeWrongHemisphere = new TownCandidate(UUID.randomUUID(), 100, 0, 35, 3, -55.0);
        TownCandidate equatorTown = new TownCandidate(UUID.randomUUID(), 50, 0, 30, 3, 0.0);

        List<TownCandidate> towns = List.of(smallNear, bigInRange, hugeOutOfRange, hugeWrongHemisphere, equatorTown);
        Optional<TownCandidate> picked = SeasonalGiants.pickTarget(
                Hemisphere.NORTH, northWinterDay, 0, 0, 512.0, towns);

        assertEquals(Optional.of(bigInRange), picked);

        // No northern winter target in southern winter.
        double southWinterDay = Reckonings.FALL.monthIndex("highsun") * 14.0 + 5.0;
        assertEquals(Optional.empty(),
                SeasonalGiants.pickTarget(Hemisphere.NORTH, southWinterDay, 0, 0, 512.0, towns));
        assertEquals(Optional.of(hugeWrongHemisphere),
                SeasonalGiants.pickTarget(Hemisphere.SOUTH, southWinterDay, 0, 0, 512.0, towns));
    }

    @Test
    void grantsOneGiantPerLocalWinterPerHemisphere() {
        Tracker tracker = new Tracker();
        int frostDay = Reckonings.FALL.monthIndex("frost") * 14 + 2;
        int hungerDay = Reckonings.FALL.monthIndex("hunger") * 14 + 10;
        int southWinterDay = Reckonings.FALL.monthIndex("highsun") * 14 + 4;
        int nextNorthWinter = frostDay + SeasonalGiants.YEAR_DAYS;

        TownCandidate northCity = new TownCandidate(UUID.randomUUID(), 120, 40, 14, 1, 52.0);
        TownCandidate southCity = new TownCandidate(UUID.randomUUID(), 80, -40, 12, 1, -52.0);
        List<TownCandidate> towns = List.of(northCity, southCity);

        // First northern winter triggers once; second check in the same winter yields empty.
        assertEquals(Optional.of(northCity),
                tracker.poll(frostDay, Hemisphere.NORTH, frostDay, 0, 0, 512.0, towns));
        assertEquals(Optional.empty(),
                tracker.poll(hungerDay, Hemisphere.NORTH, hungerDay, 0, 0, 512.0, towns));

        // Southern winter still triggers independently for the southern hemisphere.
        assertEquals(Optional.of(southCity),
                tracker.poll(southWinterDay, Hemisphere.SOUTH, southWinterDay, 0, 0, 512.0, towns));
        assertEquals(Optional.empty(),
                tracker.poll(southWinterDay + 5L, Hemisphere.SOUTH, southWinterDay + 5.0, 0, 0, 512.0, towns));

        // The following year's northern winter opens a new giant cycle.
        assertEquals(Optional.of(northCity),
                tracker.poll(nextNorthWinter, Hemisphere.NORTH, frostDay, 0, 0, 512.0, towns));
    }
}
