package com.cybersicilian.exile.rules.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MetalVerbsTest {
    @Test
    void holdoverKeepsOnlyWhatAKillDidNotNeed() {
        assertEquals(6.0F, MetalVerbs.heldOver(10.0F, 4.0F, 20.0F), 1e-6F);
        assertEquals(0.0F, MetalVerbs.heldOver(4.0F, 10.0F, 20.0F), 1e-6F);    // the foe lives: nothing left over
        assertEquals(0.0F, MetalVerbs.heldOver(10.0F, 10.0F, 20.0F), 1e-6F);   // an exact kill leaves nothing
        assertEquals(0.0F, MetalVerbs.heldOver(10.0F, 0.0F, 20.0F), 1e-6F);    // a blow on the dead holds nothing
    }

    @Test
    void holdoverNeverHoldsMoreThanTheFoeHeld() {
        assertEquals(8.0F, MetalVerbs.heldOver(500.0F, 1.0F, 8.0F), 1e-6F);
    }

    @Test
    void aHoldLastsUntilItsTick() {
        assertTrue(MetalVerbs.holds(99, 100));
        assertFalse(MetalVerbs.holds(100, 100));
        assertFalse(MetalVerbs.holds(5, 0));   // never set
    }

    @Test
    void dynamoChargesByTheWorkDone() {
        assertEquals(60, MetalVerbs.chargeForBlock(1.5F));          // stone
        assertEquals(MetalVerbs.CHARGE_MAX, MetalVerbs.chargeForBlock(50.0F));   // obsidian: capped
        assertEquals(MetalVerbs.CHARGE_MIN, MetalVerbs.chargeForBlock(0.1F));
        assertEquals(0, MetalVerbs.chargeForBlock(0.0F));           // a flower broken at a touch is no work
        assertEquals(0, MetalVerbs.chargeForBlock(-1.0F));          // bedrock's hardness
        assertEquals(160, MetalVerbs.chargeForBlow(8.0F));
        assertEquals(MetalVerbs.CHARGE_MAX, MetalVerbs.chargeForBlow(100.0F));
        assertEquals(0, MetalVerbs.chargeForBlow(0.0F));
    }

    @Test
    void ablativeTakesAQuarterAPieceAndAFullSuitTakesAll() {
        assertEquals(0.0F, MetalVerbs.ablated(8.0F, 0), 1e-6F);
        assertEquals(2.0F, MetalVerbs.ablated(8.0F, 1), 1e-6F);
        assertEquals(6.0F, MetalVerbs.ablated(8.0F, 3), 1e-6F);
        assertEquals(8.0F, MetalVerbs.ablated(8.0F, 4), 1e-6F);
        assertEquals(8.0F, MetalVerbs.ablated(8.0F, 9), 1e-6F);
        assertEquals(0.0F, MetalVerbs.ablated(0.0F, 4), 1e-6F);
    }

    @Test
    void ablativePlatesPayForWhatTheyTake() {
        assertEquals(4, MetalVerbs.ablativeWear(8.0F));    // a quarter of 8 is 2 points, 2 durability a point
        assertEquals(1, MetalVerbs.ablativeWear(1.0F));    // a tick of burning still costs a point
        assertEquals(1, MetalVerbs.ablativeWear(0.1F));
        assertEquals(0, MetalVerbs.ablativeWear(0.0F));
        assertEquals(25, MetalVerbs.ablativeWear(50.0F));
    }
}
