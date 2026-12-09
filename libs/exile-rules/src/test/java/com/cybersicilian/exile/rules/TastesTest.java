package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TastesTest {
    private static final String RAW_MEAT = Tastes.tag("c:foods/raw_meat");
    private static final String VEG = Tastes.tag("c:foods/vegetable");
    private static final Tastes.Palate CARNIVORE = new Tastes.Palate(Set.of(RAW_MEAT), Set.of(VEG));

    @Test
    void relishedAndDislikedFoods() {
        assertEquals(Tastes.Taste.RELISH, CARNIVORE.taste(List.of("minecraft:beef", RAW_MEAT, Tastes.tier(FoodTier.RAW))));
        assertEquals(Tastes.Taste.DISLIKE, CARNIVORE.taste(List.of("minecraft:carrot", VEG)));
        assertEquals(Tastes.Taste.PLAIN, CARNIVORE.taste(List.of("minecraft:bread", Tastes.tag("c:foods/bread"))));
    }

    @Test
    void noPalateNoTastes() {
        assertTrue(Tastes.Palate.NONE.isEmpty());
        assertEquals(Tastes.Taste.PLAIN, Tastes.Palate.NONE.taste(List.of(RAW_MEAT)));
        assertEquals(Tastes.Taste.PLAIN, CARNIVORE.taste(null));
    }

    @Test
    void theMostSpecificMarkDecides() {
        // relishes raw meat, but not rotten flesh in particular: the item beats the tag
        Tastes.Palate p = new Tastes.Palate(Set.of(RAW_MEAT), Set.of("minecraft:rotten_flesh"));
        assertEquals(Tastes.Taste.DISLIKE, p.taste(List.of("minecraft:rotten_flesh", RAW_MEAT)));
        // relishes complex dishes, can't stomach vegetables: a vegetable stew is disliked (a tag beats a tier)
        Tastes.Palate q = new Tastes.Palate(Set.of(Tastes.tier(FoodTier.COMPLEX)), Set.of(VEG));
        assertEquals(Tastes.Taste.DISLIKE, q.taste(List.of("x:stew", VEG, Tastes.tier(FoodTier.COMPLEX))));
        assertEquals(Tastes.Taste.RELISH, q.taste(List.of("x:pie", Tastes.tier(FoodTier.COMPLEX))));
    }

    @Test
    void dislikeWinsATie() {
        Tastes.Palate p = new Tastes.Palate(Set.of(RAW_MEAT), Set.of(Tastes.tag("c:foods/food_poisoning")));
        assertEquals(Tastes.Taste.DISLIKE, p.taste(List.of("minecraft:chicken", RAW_MEAT, Tastes.tag("c:foods/food_poisoning"))));
    }

    @Test
    void tasteScalesTheMealQuality() {
        FoodConfig cfg = FoodConfig.DEFAULTS;
        double plain = Cuisine.mealQuality(Spoilage.Stage.GOOD, 1, cfg);
        assertEquals(plain, Cuisine.mealQuality(Spoilage.Stage.GOOD, 1, Tastes.Taste.PLAIN, cfg), 1e-9);
        assertEquals(plain * Tastes.RELISH, Cuisine.mealQuality(Spoilage.Stage.GOOD, 1, Tastes.Taste.RELISH, cfg), 1e-9);
        assertEquals(plain * Tastes.DISLIKE, Cuisine.mealQuality(Spoilage.Stage.GOOD, 1, Tastes.Taste.DISLIKE, cfg), 1e-9);
        assertEquals(plain, Cuisine.mealQuality(Spoilage.Stage.GOOD, 1, null, cfg), 1e-9);
        assertEquals(0, Cuisine.mealQuality(Spoilage.Stage.ROTTEN, 0, Tastes.Taste.RELISH, cfg), 1e-9, "relish never saves rot");
    }

    @Test
    void aRelishedMealFillsTheStomachMore() {
        Food beef = new Food("minecraft:beef", 300, new Nutrients(0, 10, 6, 0), Spoilage.Shelf.NEVER, FoodTier.RAW);
        Stomach plain = new Stomach(RulesConfig.DEFAULTS);
        Stomach relished = new Stomach(RulesConfig.DEFAULTS);
        plain.eat(beef, 1.0);
        relished.eat(beef, Tastes.Taste.RELISH.factor());
        assertEquals(plain.average().protein() * Tastes.RELISH, relished.average().protein(), 1e-9);
    }
}
