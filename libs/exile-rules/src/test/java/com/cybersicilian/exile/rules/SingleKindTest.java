package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SingleKindTest {
    @Test
    void aGrantNamesItsSlotType() {
        assertEquals("kind_slot.ore_bag", SingleKind.grant("ore_bag"));
    }

    @Test
    void slotsFollowTheGrantsUpToARow() {
        assertEquals(0, SingleKind.slots(0));
        assertEquals(2, SingleKind.slots(2));
        assertEquals(SingleKind.MAX, SingleKind.slots(40));
        assertEquals(0, SingleKind.slots(-3));
    }

    @Test
    void playersKeepTheKindsAndThePoolNeverTakesTheirItems() {
        for (String kind : SingleKind.SLOTS) {
            assertTrue(Accessories.playerHas(kind), kind);
            assertFalse(Accessories.poolTakes(kind), kind);
        }
    }

    @Test
    void theBonusIsWhatTheDataSizeLacks() {
        assertEquals(2, SingleKind.bonus(2, 0));
        assertEquals(1, SingleKind.bonus(2, 1));
        assertEquals(0, SingleKind.bonus(1, 3));
        assertEquals(SingleKind.MAX, SingleKind.bonus(99, 0));
    }
}
