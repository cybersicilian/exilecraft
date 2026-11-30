package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class AmmoTest {
    @Test
    void everyoneStartsWithOneSlot() {
        assertEquals(1, Ammo.slots(p -> false));
    }

    @Test
    void eachGrowthPerkOpensOneMoreUpToThree() {
        assertEquals(2, Ammo.slots(Set.of("tailoring.quivers")::contains));
        assertEquals(2, Ammo.slots(Set.of("tailoring.pouches")::contains));
        assertEquals(3, Ammo.slots(Set.of("tailoring.quivers", "tailoring.pouches")::contains));
        assertEquals(Ammo.MAX, Ammo.slots(p -> true));
    }

    @Test
    void otherPerksOpenNothing() {
        assertEquals(1, Ammo.slots(Set.of("tailoring.saddler", "alchemy.deep_pot")::contains));
    }

    @Test
    void bonusIsWhatTheDataPackSizeLacks() {
        assertEquals(0, Ammo.bonus(1, 1));
        assertEquals(2, Ammo.bonus(3, 1));
        assertEquals(0, Ammo.bonus(1, 2));     // a pack that already gives more is never cut
        assertEquals(2, Ammo.bonus(9, 1));     // capped at MAX
    }

    @Test
    void pickupOnlyTopsUpAHeldStack() {
        assertEquals(0, Ammo.room(0, 64, 5));  // empty slot stays empty
        assertEquals(5, Ammo.room(10, 64, 5));
        assertEquals(4, Ammo.room(60, 64, 5));
        assertEquals(0, Ammo.room(64, 64, 5));
    }

    @Test
    void eachKindIsItsOwnSlotType() {
        assertEquals("ammo", Ammo.Kind.ARROWS.slot());
        assertEquals("bullets", Ammo.Kind.BULLETS.slot());
        assertEquals(Ammo.SLOT, Ammo.Kind.ARROWS.slot());
    }

    @Test
    void slotsGiveWhatTheyHoldBeforeTheBag() {
        assertEquals(6, Ammo.fromSlots(10, 6));
        assertEquals(4, Ammo.fromSlots(4, 6));   // the bag gives the other 2
        assertEquals(0, Ammo.fromSlots(0, 6));
        assertEquals(0, Ammo.fromSlots(5, 0));
    }
}
