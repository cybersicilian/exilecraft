package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AccessorySlotsTest {
    @Test
    void playersKeepThePoolTheirOwnSlotsAmmoAndShield() {
        for (String kept : new String[] {"curio", "back", "spellbook", "linked_typewriter", "ammo", "bullets", "shield", "fused"})
            assertTrue(Accessories.playerHas(kept), kept);
    }

    @Test
    void everyPerKindSlotGoes() {
        for (String cut : new String[] {"ring", "necklace", "hat", "face", "hand", "wrist", "belt", "anklet", "shoes",
                "charm", "cape", "aether:shield_slot", "sentient_armour_socket", "head", "body"})
            assertFalse(Accessories.playerHas(cut), cut);
    }

    @Test
    void wornShieldDrawsOnlyIntoAnEmptyOffHand() {
        assertTrue(WornShield.draws(true, true));
        assertFalse(WornShield.draws(false, true));
        assertFalse(WornShield.draws(true, false));
    }

    @Test
    void drawnShieldWaitsForTheBlockThenGoesBack() {
        assertFalse(WornShield.returns(100, 100, false));   // the use packet hasn't landed yet
        assertFalse(WornShield.returns(110, 100, true));    // still blocking
        assertTrue(WornShield.returns(100 + WornShield.GRACE_TICKS, 100, false));
    }
}
