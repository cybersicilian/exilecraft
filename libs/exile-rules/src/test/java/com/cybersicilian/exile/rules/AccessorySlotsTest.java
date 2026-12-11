package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AccessorySlotsTest {
    @Test
    void theImplantFrameGrowsThePoolButNeverPastItsMost() {
        assertEquals(2, Accessories.poolBonus(Accessories.FRAME_POOL, Accessories.POOL_START), "3 grows to 5");
        assertEquals(1, Accessories.poolBonus(Accessories.FRAME_POOL, 5), "only up to the most");
        assertEquals(0, Accessories.poolBonus(Accessories.FRAME_POOL, Accessories.POOL_MAX), "Mantlefolk are already full");
        assertEquals(0, Accessories.poolBonus(0, Accessories.POOL_START), "no frame, no slots");
    }

    @Test
    void playersKeepThePoolTheirOwnSlotsAmmoAndShield() {
        for (String kept : new String[] {"curio", "back", "spellbook", "ammo", "bullets", "shield", "fused"})
            assertTrue(Accessories.playerHas(kept), kept);
    }

    @Test
    void everyPerKindSlotGoes() {
        for (String cut : new String[] {"ring", "necklace", "hat", "face", "hand", "wrist", "belt", "anklet", "shoes",
                "charm", "cape", "aether:shield_slot", "sentient_armour_socket", "head", "body", "linked_typewriter"})
            assertFalse(Accessories.playerHas(cut), cut);
    }

    @Test
    void thePoolTakesEveryKindButWingsAmmoShieldsAndOwnSlots() {
        for (String taken : new String[] {"curio", "ring", "necklace", "hat", "hand", "charm", "cape", "belt", "atlas",
                "informational", "aether:gloves_slot", "aether:shield_slot", "aether:pendant_slot"})
            assertTrue(Accessories.poolTakes(taken), taken);
        for (String apart : new String[] {"back", "ammo", "bullets", "shield", "spellbook", "fused"})
            assertFalse(Accessories.poolTakes(apart), apart);
    }

    @Test
    void thePoolIsNotAnotherKind() {
        for (String pool : new String[] {"curio", "pocket", "any", "back"}) assertFalse(Accessories.otherKind(pool), pool);
        assertTrue(Accessories.otherKind("aether:gloves_slot"));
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
