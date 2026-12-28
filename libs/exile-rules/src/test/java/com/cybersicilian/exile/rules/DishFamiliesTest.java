package com.cybersicilian.exile.rules;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DishFamiliesTest {
    private final DishFamilies families = new DishFamilies(Map.of("mint", "tea", "rose", "tea", "iced", "coffee"));

    @Test void collectionKeepsTheFlavourAndTheFamilyPaysOnce() {
        var tastes = new HashMap<String, FoodTier>();
        var paid = new HashMap<String, FoodTier>();
        assertFalse(families.taste(tastes, paid, "mint", FoodTier.RAW));
        assertTrue(families.taste(tastes, paid, "mint", FoodTier.COOKED));
        assertFalse(families.taste(tastes, paid, "rose", FoodTier.COOKED));
        assertEquals(2, tastes.size());
        assertEquals(1, Cuisine.heartPoints(paid));
        assertFalse(families.taste(tastes, paid, "rose", FoodTier.COMPLEX));
        assertEquals(2, Cuisine.heartPoints(paid));
        assertTrue(families.taste(tastes, paid, "iced", FoodTier.COOKED));
        assertEquals(3, Cuisine.heartPoints(paid));
        assertTrue(families.seen("rose", "mint"::equals));
        assertFalse(families.seen("iced", "mint"::equals));
        assertNotEquals(families.key("tea"), families.key("mint"));
    }

    @Test void legacyCreditSurvivesAndCannotPayAgain() {
        var paid = new HashMap<>(Map.of("rose", FoodTier.COMPLEX, "mint", FoodTier.COOKED));
        var tastes = new HashMap<>(paid);
        assertFalse(families.taste(tastes, paid, "mint", FoodTier.COMPLEX));
        assertEquals(3, Cuisine.heartPoints(paid));
        assertEquals(FoodTier.COMPLEX, tastes.get("mint"));
    }

    @Test void flavoursPoolCaloriesAndRepeatsButKeepTheirItemIds() {
        var s = new Stomach(RulesConfig.DEFAULTS, FoodConfig.DEFAULTS, families::key);
        s.restore(new Stomach.Entry("mint", 125, Nutrients.ZERO, FoodTier.COOKED));
        assertEquals(s.repeatFactor("mint"), s.repeatFactor("rose"));
        assertTrue(s.repeatFactor("rose") < s.repeatFactor("iced"));
        s.restore(new Stomach.Entry("rose", 125, Nutrients.ZERO, FoodTier.COOKED));
        assertEquals(1, s.variety());
        s.restore(new Stomach.Entry("iced", 250, Nutrients.ZERO, FoodTier.COOKED));
        assertEquals(1 + RulesConfig.DEFAULTS.varietyPerDish(), s.variety());
        assertEquals("mint", s.entries().iterator().next().foodId());
    }
}
