package com.cybersicilian.exile.rules.gadget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TrinketsTest {
    @Test
    void everyPieceHasItsOwnVerb() {
        Set<Trinkets.Verb> verbs = EnumSet.noneOf(Trinkets.Verb.class);
        Set<String> ids = new HashSet<>();
        for (Trinkets.Piece p : Trinkets.ALL) {
            assertTrue(verbs.add(p.verb()), p.id() + " shares a verb");
            assertTrue(ids.add(p.id()), p.id() + " is listed twice");
            assertTrue(p.act() >= 1 && p.act() <= 10, p.id() + " has no act");
        }
        assertEquals(EnumSet.allOf(Trinkets.Verb.class), verbs);
    }

    @Test
    void aStompNeedsAFallAndGrowsWithIt() {
        assertEquals(0, Trinkets.stomp(1));
        assertEquals(4, Trinkets.stomp(3));
        assertTrue(Trinkets.stomp(10) > Trinkets.stomp(4));
    }

    @Test
    void theSpringsLeapHigherTheLongerTheyAreHeld() {
        assertEquals(0, Trinkets.leap(Trinkets.COIL_MIN - 1));
        assertTrue(Trinkets.leap(Trinkets.COIL_MIN) > Trinkets.JUMP);
        assertTrue(Trinkets.leap(20) > Trinkets.leap(10));
        assertEquals(Trinkets.leap(Trinkets.COIL_FULL), Trinkets.leap(200));
        assertTrue(Trinkets.leapCost(Trinkets.COIL_FULL) > Trinkets.leapCost(Trinkets.COIL_MIN));
        assertEquals(0, Trinkets.leapHeight(0));
        double full = Trinkets.leapHeight(Trinkets.COIL_FULL);
        assertTrue(full > 4 && full < 8, "a full coil clears a wall, not a tower: " + full);
    }

    @Test
    void theSolesHoldOnlyAWalkOffALedgeAndOnlyAMoment() {
        assertTrue(Trinkets.strides(1, true, false));
        assertTrue(Trinkets.strides(Trinkets.AIR_STEP_TICKS, true, false));
        assertFalse(Trinkets.strides(Trinkets.AIR_STEP_TICKS + 1, true, false));
        assertFalse(Trinkets.strides(1, false, false), "a jump is not a stride");
        assertFalse(Trinkets.strides(1, true, true), "sneaking steps down");
    }

    @Test
    void manaPaysForABlowFirst() {
        assertEquals(new Trinkets.Split(0, 12), Trinkets.aegis(4, 30));
        Trinkets.Split through = Trinkets.aegis(10, 15);
        assertEquals(5, through.health());
        assertEquals(15, through.mana());
        assertEquals(new Trinkets.Split(6, 0), Trinkets.aegis(6, 0));
    }

    @Test
    void theCuffBleedsOnlyAnEmptyBarAndNeverTheLastBlood() {
        assertTrue(Trinkets.bleeds(5, 100, 20));
        assertFalse(Trinkets.bleeds(50, 100, 20));
        assertFalse(Trinkets.bleeds(0, 100, Trinkets.BLOOD_PRICE * 2));
        assertFalse(Trinkets.bleeds(0, 0, 20), "no bar, nothing to fill");
    }

    @Test
    void theCapMendsEachSecondOnceStill() {
        assertFalse(Trinkets.mends(Trinkets.MEND_STILL - 1));
        assertTrue(Trinkets.mends(Trinkets.MEND_STILL));
        assertFalse(Trinkets.mends(Trinkets.MEND_STILL + 1));
        assertTrue(Trinkets.mends(Trinkets.MEND_STILL + Trinkets.MEND_EVERY));
    }

    @Test
    void anEmptyBagSwingsFastest() {
        assertEquals(Trinkets.LIGHT_MOST, Trinkets.light(36, 36));
        assertEquals(0, Trinkets.light(0, 36));
        assertTrue(Trinkets.light(30, 36) > Trinkets.light(10, 36));
    }

    @Test
    void theBracerTurnsOnWhereTheBlowCameFrom() {
        assertEquals(7.5f, Trinkets.flank(10, 1));
        assertEquals(12.5f, Trinkets.flank(10, -1));
        assertEquals(10, Trinkets.flank(10, 0));
    }

    @Test
    void thePebbleHoldsWhatItSatByAndFades() {
        assertEquals(Trinkets.HEARTH_SECONDS, Trinkets.hearth(0, true, true));
        assertEquals(-Trinkets.HEARTH_SECONDS, Trinkets.hearth(40, false, true));
        assertEquals(39, Trinkets.hearth(40, false, false));
        assertEquals(-39, Trinkets.hearth(-40, false, false));
        assertEquals(0, Trinkets.hearth(0, false, false));
    }

    @Test
    void theEarringHalvesTheGapAndNeverDulls() {
        assertEquals(0.5, Trinkets.listen(0.1));
        assertEquals(0.8, Trinkets.listen(0.8));
    }
}
