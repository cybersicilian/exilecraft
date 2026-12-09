package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PicklingTest {
    @Test
    void aBottleCoversFourPieces() {
        Pickling.Crock c = Pickling.Crock.EMPTY.pour();
        assertEquals(Pickling.COVER, c.brine());
        assertEquals(0, Pickling.Crock.EMPTY.room(10), "no brine, nothing goes in");
        assertEquals(4, c.room(10));
        assertEquals(2, c.room(2));
    }

    @Test
    void theLidGoesOnWhenTheBrineIsUsedUp() {
        Pickling.Crock c = Pickling.Crock.EMPTY.pour().add(3, 10);
        assertFalse(c.sealed(), "one piece of brine left: still open");
        c = c.add(5, 11);
        assertTrue(c.sealed());
        assertEquals(4, c.pieces());
        assertEquals(0, c.brine());
        assertEquals(11, c.sealedDay());
        assertSame(c, c.add(1, 12), "nothing goes in under the lid");
        assertFalse(c.takesVinegar());
    }

    @Test
    void sealingByHandKeepsTheBrineLeft() {
        Pickling.Crock c = Pickling.Crock.EMPTY.pour().pour().add(3, 0).seal(2);
        assertTrue(c.sealed());
        assertEquals(5, c.brine());
        Pickling.Crock out = c.emptied();
        assertFalse(out.sealed());
        assertEquals(0, out.pieces());
        assertEquals(5, out.brine(), "unused brine waits for the next batch");
    }

    @Test
    void anEmptyCrockDoesNotSeal() {
        Pickling.Crock c = Pickling.Crock.EMPTY.pour();
        assertSame(c, c.seal(5));
    }

    @Test
    void aFullCrockTakesNoMoreBrineOrPieces() {
        Pickling.Crock c = Pickling.Crock.EMPTY;
        for (int i = 0; i < 5; i++) c = c.pour();
        assertEquals(Pickling.CAPACITY, c.brine(), "brine past a full crock is lost");
        assertFalse(c.takesVinegar());
        c = c.add(20, 3);
        assertEquals(Pickling.CAPACITY, c.pieces());
        assertTrue(c.sealed(), "a full crock seals itself");
    }

    @Test
    void threeSealedDaysPickle() {
        Pickling.Crock c = Pickling.Crock.EMPTY.pour().add(4, 100);
        assertFalse(c.ready(102));
        assertEquals(2.0 / 3.0, c.progress(102), 1e-9);
        assertTrue(c.ready(103));
        assertEquals(1.0, c.progress(200), 1e-9);
        assertEquals(0, Pickling.Crock.EMPTY.pour().progress(500), 1e-9, "an open crock has not begun");
    }

    @Test
    void pickledFoodKeepsSixTimesAndIsSafeRaw() {
        Spoilage.Shelf raw = Spoilage.FoodGroup.RAW_FISH.shelf();
        assertEquals(raw.rotDays() * 6, Pickling.pickledShelf(raw).rotDays(), 1e-9);
        assertSame(Spoilage.Shelf.NEVER, Pickling.pickledShelf(Spoilage.Shelf.NEVER));
        Food herring = new Food("minecraft:cod", 200, new Nutrients(0, 20, 2, 0), raw, FoodTier.RAW, 0.3);
        Food p = Pickling.pickled(herring);
        assertEquals(0, p.poisonChance(), 1e-9);
        assertEquals(FoodTier.CAMPFIRE, p.tier());
        assertEquals(herring.calories(), p.calories());
    }

    @Test
    void cucumbersComeOutPickles() {
        assertEquals("culturaldelights:pickle", Pickling.becomes("culturaldelights:cucumber"));
        assertEquals("culturaldelights:pickled_egg", Pickling.becomes("minecraft:egg"));
        assertEquals("farmersdelight:cabbage", Pickling.becomes("farmersdelight:cabbage"));
    }
}
