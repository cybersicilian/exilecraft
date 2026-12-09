package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CuringTest {
    @Test
    void onlyCoolRoomsCure() {
        assertTrue(Curing.cool(Spoilage.Storage.CELLAR));
        assertTrue(Curing.cool(Spoilage.Storage.ICEBOX));
        assertTrue(Curing.cool(Spoilage.Storage.COLD_ROOM));
        assertFalse(Curing.cool(Spoilage.Storage.WARM));
        assertFalse(Curing.cool(Spoilage.Storage.HOT));
    }

    @Test
    void threeCoolDaysCure() {
        Curing.Hook h = Curing.Hook.hung(10).advance(12, Spoilage.Storage.CELLAR);
        assertFalse(h.cured(), "two cool days are not enough");
        assertEquals(2.0 / 3.0, h.progress(), 1e-9);
        h = h.advance(13, Spoilage.Storage.CELLAR);
        assertTrue(h.cured());
        assertEquals(1.0, h.progress(), 1e-9);
    }

    @Test
    void warmDaysCureNothingButAgeTheCut() {
        Curing.Hook h = Curing.Hook.hung(0).advance(5, Spoilage.Storage.WARM);
        assertFalse(h.cured());
        assertEquals(0, h.coolDays(), 1e-9);
        assertEquals(5, h.keptDays(), 1e-9);
        assertEquals(20, h.settledBatchDay(20), "a warm room ages it day for day");
    }

    @Test
    void theSeasonDecides() {
        // hung in a shed through the turn of the season: warm for two days, then cool
        Curing.Hook h = Curing.Hook.hung(0).advance(2, Spoilage.Storage.WARM).advance(5, Spoilage.Storage.CELLAR);
        assertTrue(h.cured());
        assertEquals(5, h.hungDays());
    }

    @Test
    void aCutTakenDownUncuredSettlesItsDay() {
        Curing.Hook cellar = Curing.Hook.hung(0).advance(2, Spoilage.Storage.CELLAR);
        assertEquals(101, cellar.settledBatchDay(100), "a cellar ages it half as fast");
        Curing.Hook hot = Curing.Hook.hung(0).advance(4, Spoilage.Storage.HOT);
        assertEquals(98, hot.settledBatchDay(100), "a hot room ages it faster");
    }

    @Test
    void advancingToTheSameDayChangesNothing() {
        Curing.Hook h = Curing.Hook.hung(7);
        assertSame(h, h.advance(7, Spoilage.Storage.CELLAR));
        assertSame(h, h.advance(6, Spoilage.Storage.CELLAR));
    }

    @Test
    void agingNeedsThePerkAndAddsAtMostTwoGrades() {
        assertEquals(0, Curing.agedGrades(30, false));
        assertEquals(0, Curing.agedGrades(2, true));
        assertEquals(0, Curing.agedGrades(9, true));
        assertEquals(1, Curing.agedGrades(10, true));
        assertEquals(2, Curing.agedGrades(17, true));
        assertEquals(2, Curing.agedGrades(100, true));
    }

    @Test
    void cheeseAgesFromItsFirstCoolDayWithThePerkOnly() {
        assertEquals(0, Curing.agedCheeseGrades(30, false), "no perk, no grades");
        assertEquals(0, Curing.agedCheeseGrades(6, true));
        assertEquals(1, Curing.agedCheeseGrades(7, true), "no cure first: seven cool days age a wheel");
        assertEquals(2, Curing.agedCheeseGrades(14, true));
        assertEquals(2, Curing.agedCheeseGrades(100, true));
    }

    @Test
    void theMarkNamesTheNextStep() {
        assertEquals(3, Curing.nextStep(1, false, false), "an uncured cut waits for its cure");
        assertEquals(0, Curing.nextStep(3, false, false), "cured, and no perk: nothing more comes");
        assertEquals(10, Curing.nextStep(3, false, true));
        assertEquals(17, Curing.nextStep(12, false, true));
        assertEquals(0, Curing.nextStep(17, false, true), "fully aged");
        assertEquals(7, Curing.nextStep(0, true, true), "a wheel has no cure step");
        assertEquals(14, Curing.nextStep(8, true, true));
        assertEquals(0, Curing.nextStep(14, true, true));
        assertEquals(0, Curing.nextStep(2, true, false));
    }

    @Test
    void curedFoodKeepsLongerAndIsSafeRaw() {
        Spoilage.Shelf raw = Spoilage.FoodGroup.RAW_MEAT.shelf();
        Spoilage.Shelf cured = Curing.curedShelf(raw);
        assertEquals(raw.rotDays() * Curing.KEEPS, cured.rotDays(), 1e-9);
        assertSame(Spoilage.Shelf.NEVER, Curing.curedShelf(Spoilage.Shelf.NEVER));

        Food ham = new Food("farmersdelight:ham", 600, new Nutrients(0, 20, 12, 0), raw, FoodTier.RAW, 0.3);
        Food c = Curing.cured(ham);
        assertEquals(0, c.poisonChance(), 1e-9);
        assertEquals(FoodTier.CAMPFIRE, c.tier());
        assertEquals(ham.calories(), c.calories());
        Food dish = new Food("x:dish", 600, Nutrients.ZERO, raw, FoodTier.COOKED, 0);
        assertEquals(FoodTier.COOKED, Curing.cured(dish).tier(), "a higher tier stays");
    }

    @Test
    void thePinkCureKeepsSixteenTimes() {
        Spoilage.Shelf raw = Spoilage.FoodGroup.RAW_MEAT.shelf();
        assertEquals(raw.rotDays() * Curing.NITRE_KEEPS, Curing.curedShelf(raw, true).rotDays(), 1e-9);
        assertEquals(raw.rotDays() * Curing.KEEPS, Curing.curedShelf(raw, false).rotDays(), 1e-9);
        assertEquals(2 * Curing.curedShelf(raw).rotDays(), Curing.curedShelf(raw, true).rotDays(), 1e-9, "twice the larder cure");
        assertSame(Spoilage.Shelf.NEVER, Curing.curedShelf(Spoilage.Shelf.NEVER, true));
    }

    @Test
    void takeTheMostCuredAndHangOnTheFirstFreeHook() {
        Curing.Hook[] hooks = new Curing.Hook[Curing.HOOKS];
        assertEquals(-1, Curing.pick(hooks));
        assertEquals(0, Curing.free(hooks));
        hooks[0] = new Curing.Hook(5, 1, 1, 2);
        hooks[2] = new Curing.Hook(5, 4, 2, 4);
        assertEquals(2, Curing.pick(hooks));
        assertEquals(1, Curing.free(hooks));
        hooks[1] = hooks[3] = Curing.Hook.hung(5);
        assertEquals(-1, Curing.free(hooks));
    }
}
