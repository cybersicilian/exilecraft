package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LawRulesTest {
    @Test
    void aTownsTemperIsStableForItsId() {
        UUID town = UUID.randomUUID();
        long seed = LawRules.seed(town);
        Charter.Temper first = LawRules.temper(seed, 12, true);
        for (int i = 0; i < 5; i++) assertEquals(first, LawRules.temper(seed, 12, true));
    }

    @Test
    void onlyATownBySeaRollsAFreePort() {
        boolean coastPort = false;
        for (long seed = 0; seed < 400; seed++) {
            assertNotEquals(Charter.Temper.FREE_PORT, LawRules.temper(seed, 40, false));
            coastPort |= LawRules.temper(seed, 40, true) == Charter.Temper.FREE_PORT;
        }
        assertTrue(coastPort);
    }

    @Test
    void biggerTownsAreStricter() {
        Map<Charter.Temper, Integer> hamlet = tally(3), city = tally(40);
        assertTrue(city.get(Charter.Temper.STRICT) > hamlet.get(Charter.Temper.STRICT));
        assertTrue(city.get(Charter.Temper.LAX) < hamlet.get(Charter.Temper.LAX));
    }

    private static Map<Charter.Temper, Integer> tally(int population) {
        Map<Charter.Temper, Integer> out = new EnumMap<>(Charter.Temper.class);
        for (Charter.Temper t : Charter.Temper.values()) out.put(t, 0);
        for (long seed = 0; seed < 2000; seed++) out.merge(LawRules.temper(seed * 7919, population, false), 1, Integer::sum);
        return out;
    }

    @Test
    void locksGrowWithTheTown() {
        assertEquals(LockTier.IRON, LawRules.lockTier(4));
        assertEquals(LockTier.IRON, LawRules.lockTier(LawRules.TOWN - 1));
        assertEquals(LockTier.BRASS, LawRules.lockTier(LawRules.TOWN));
        assertEquals(LockTier.STEEL, LawRules.lockTier(LawRules.CITY));
    }

    @Test
    void aBurglaryIsALevelAGarnetHundredUpToEight() {
        assertEquals(0, LawRules.burgleLevel(99));
        assertEquals(3, LawRules.burgleLevel(350));
        assertEquals(LawRules.MAX_BURGLE_LEVEL, LawRules.burgleLevel(1_000_000));
        assertEquals(0, LawRules.burgleLevel(-5));
    }

    @Test
    void graverCrimesCostMoreSafetyAndRegard() {
        assertTrue(LawRules.safetyDip(CrimeKind.MURDER) > LawRules.safetyDip(CrimeKind.THEFT));
        assertTrue(LawRules.witnessGrudge(CrimeKind.MURDER) < LawRules.witnessGrudge(CrimeKind.THEFT));
        assertTrue(LawRules.witnessGrudge(CrimeKind.TRESPASS) < 0);
    }

    @Test
    void innsKeepTheirDoorsOpenHousesDoNot() {
        assertTrue(LawRules.openDoors("tavern"));
        assertFalse(LawRules.openDoors("house"));
        assertFalse(LawRules.openDoors("storehouse"));
    }

    @Test
    void theThiefIsOneFixedStranger() {
        assertEquals(LawRules.A_THIEF, UUID.nameUUIDFromBytes("exile:a_thief".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
}
