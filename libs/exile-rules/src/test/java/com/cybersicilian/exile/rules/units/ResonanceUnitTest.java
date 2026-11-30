package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResonanceUnitTest {
    @Test
    void theFixedRates() {
        assertEquals(1, ResonanceUnit.LIQUID.perMb);
        assertEquals(100, ResonanceUnit.BOTANIA_MANA.perMb);
        assertEquals(1, ResonanceUnit.ARS_SOURCE.perMb);
        assertEquals(1, ResonanceUnit.VITAE_LP.perMb);
        assertEquals(1, ResonanceUnit.GOETY_SOUL.perMb);
    }

    @Test
    void aCostRoundsUpAndIsNeverNegative() { // #645: a focus's soul cost from the body bar
        assertEquals(25, ResonanceUnit.GOETY_SOUL.costMb(25));
        assertEquals(0, ResonanceUnit.GOETY_SOUL.costMb(-3));
        assertEquals(3, ResonanceUnit.BOTANIA_MANA.costMb(250)); // 2.5 mB of mana costs 3 whole R
        assertEquals(1, ResonanceUnit.BOTANIA_MANA.costMb(1));
    }

    @Test
    void onlyWholeMbCrossTheFace() {
        assertEquals(2, ResonanceUnit.BOTANIA_MANA.wholeMb(250));
        assertEquals(0, ResonanceUnit.BOTANIA_MANA.wholeMb(99));
        assertEquals(0, ResonanceUnit.BOTANIA_MANA.wholeMb(-500));
        assertEquals(10_000, ResonanceUnit.BOTANIA_MANA.wholeMb(1_000_000)); // a full mana pool is 10 buckets
        assertEquals(100, ResonanceUnit.BOTANIA_MANA.wholeMb(10_000));       // a diluted pool is 100 mB
    }

    @Test
    void fillTakesWholeMbOfFreeRoom() {
        var mana = ResonanceUnit.BOTANIA_MANA;
        assertEquals(1000, mana.fillable(0, 1_000_000, 1000));
        assertEquals(3, mana.fillable(999_650, 1_000_000, 1000)); // 350 mana of room: 3 mB, the rest refused
        assertEquals(0, mana.fillable(999_950, 1_000_000, 1000));
        assertEquals(0, mana.fillable(0, 1_000_000, 0));
        assertEquals(0, mana.fillable(0, 1_000_000, -5));
    }

    @Test
    void drainGivesWholeMbAndLeavesTheRest() {
        var mana = ResonanceUnit.BOTANIA_MANA;
        assertEquals(2, mana.drainable(250, 1000));
        assertEquals(1000, mana.drainable(1_000_000, 1000));
        assertEquals(0, mana.drainable(99, 1000));
        assertEquals(0, mana.drainable(1_000_000, -1));
    }

    @Test
    void aRoundTripKeepsEveryUnit() {
        var mana = ResonanceUnit.BOTANIA_MANA;
        long pool = 12_345;
        int out = mana.drainable(pool, Integer.MAX_VALUE);
        pool -= mana.fromMb(out);
        assertEquals(45, pool);
        pool += mana.fromMb(mana.fillable(pool, 1_000_000, out));
        assertEquals(12_345, pool);
    }
}
