package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The food tab's tiers, shelf lives, variety hearts, Cooking quality, table effects and the kitchen. */
class CuisineTest {
    private final RulesConfig cfg = RulesConfig.DEFAULTS;
    private final FoodConfig food = FoodConfig.DEFAULTS;

    private static Food dish(String id, int cal, double c, double p, double f, double v, FoodTier tier) {
        return new Food(id, cal, new Nutrients(c, p, f, v), Spoilage.FoodGroup.COOKED.shelf(), tier);
    }

    @Test void consecutiveBitesPayOneWholeFoodEvenWithRounding() {
        for (int kcal : List.of(0, 1, 1500, 1560, Integer.MAX_VALUE)) {
            Food bar = dish("bar", kcal, 66, 12, 48, 4, FoodTier.COOKED);
            for (int size : List.of(1, 6, 16, 25)) {
                long paid = 0;
                Nutrients total = Nutrients.ZERO;
                for (int i = 0; i < size; ++i) {
                    Food bite = bar.bite(i, size);
                    assertEquals(bar.id(), bite.id());
                    assertEquals(bar.tier(), bite.tier());
                    assertEquals(bar.shelf(), bite.shelf());
                    paid += bite.calories();
                    assertEquals((long) (i + 1) * kcal / size, paid);
                    total = total.plus(bite.nutrients());
                }
                assertArrayEquals(bar.nutrients().asArray(), total.asArray(), 1e-9);
            }
            assertThrows(IllegalArgumentException.class, () -> bar.bite(-1, 16));
            assertThrows(IllegalArgumentException.class, () -> bar.bite(16, 16));
            assertThrows(IllegalArgumentException.class, () -> bar.bite(0, 0));
        }
    }

    @Test void twoPortionsPayExactlyOneDish() {
        for (int calories : List.of(0, 1, 80, 251, Integer.MAX_VALUE)) {
            Food whole = dish("stew", calories, 1, 2, 3, 4, FoodTier.COOKED);
            Food saved = whole.remainder();
            assertEquals(calories / 2, whole.firstHalfCalories());
            assertEquals(calories, whole.firstHalfCalories() + saved.calories());
            assertEquals(whole.nutrients(), saved.nutrients());
            assertEquals(whole.id(), saved.id());
            assertEquals(whole.tier(), saved.tier());
            assertEquals(whole.shelf(), saved.shelf());
        }
    }

    // The food tab's own rows.
    private final Food roastMeat = dish("roast_meat", 400, 0, 12, 8, 0, FoodTier.CAMPFIRE);
    private final Food bread = dish("bread", 500, 16, 4, 1, 0, FoodTier.COOKED);
    private final Food porridge = dish("porridge", 450, 14, 4, 4, 2, FoodTier.COOKED);
    private final Food soup = dish("vegetable_soup", 450, 8, 3, 1, 12, FoodTier.COOKED);
    private final Food stew = dish("beef_stew", 1000, 8, 18, 10, 14, FoodTier.COMPLEX);
    private final Food pie = dish("meat_pie", 1200, 12, 16, 14, 6, FoodTier.COMPLEX);
    private final Food chowder = dish("fish_chowder", 1000, 10, 16, 12, 8, FoodTier.COMPLEX);
    private final Food ploughman = dish("ploughmans_board", 1100, 12, 14, 14, 8, FoodTier.COMPLEX);
    private final Food cake = dish("honey_cake", 800, 18, 4, 10, 2, FoodTier.COMPLEX);

    @Test
    void tiersMatterAsTheFoodTabSays() {
        Stomach roast = new Stomach(cfg);
        for (int i = 0; i < 6; i++) roast.eat(roastMeat, 1.0);
        double r = roast.mealsMultiplier();
        assertTrue(r > 0.55 && r < 0.9, "a day of roast meat is about 0.7x, was " + r);

        Stomach cooked = new Stomach(cfg);
        for (Food f : List.of(bread, porridge, soup, bread, porridge, soup)) cooked.eat(f, 1.0);
        double c = cooked.mealsMultiplier();
        assertTrue(c > 1.0 && c < 1.45, "bread, porridge and soup are about 1.2x, was " + c);

        Stomach complex = new Stomach(cfg);
        for (Food f : List.of(stew, pie, chowder, ploughman, cake)) complex.eat(f, 1.0);
        assertEquals(2.0, complex.mealsMultiplier(), 1e-9, "a rotation of complex dishes reaches 2.0x");
    }

    @Test
    void densityMultipliesByTier() {
        Food rawApple = new Food("apple", 80, new Nutrients(4, 0, 0, 6), 8);
        Food tart = new Food("tart", 80, new Nutrients(4, 0, 0, 6), Spoilage.Shelf.NEVER, FoodTier.COMPLEX);
        Stomach a = new Stomach(cfg);
        a.eat(rawApple, 1.0);
        Stomach b = new Stomach(cfg);
        b.eat(tart, 1.0);
        assertEquals(2.0 * a.average().total(), b.average().total(), 1e-9);
    }

    @Test
    void eatingTheSameAgainCountsForLess() {
        Stomach s = new Stomach(cfg);
        assertEquals(1.0, s.repeatFactor("bread"), 1e-9);
        s.eat(bread, 1.0);
        assertEquals(0.85, s.repeatFactor("bread"), 1e-9);
        for (int i = 0; i < 10; i++) s.eat(bread, 1.0);
        assertEquals(food.repeatFloor(), s.repeatFactor("bread"), 1e-9);
        assertEquals(1.0, s.repeatFactor("porridge"), 1e-9);
    }

    @Test
    void rawFoodIsNotADishForVariety() {
        Stomach s = new Stomach(cfg);
        for (String id : List.of("a", "b", "c", "d")) s.eat(new Food(id, 400, new Nutrients(4, 4, 4, 4), 8), 1.0);
        assertEquals(1.0, s.variety(), 1e-9);
    }

    @Test
    void shelfLivesFollowTheFoodGroups() {
        Spoilage.Shelf fish = Spoilage.FoodGroup.RAW_FISH.shelf();
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(0.5, fish));
        assertEquals(Spoilage.Stage.GOOD, Spoilage.stage(1.0, fish));
        assertEquals(Spoilage.Stage.ROTTEN, Spoilage.stage(3.0, fish));

        Spoilage.Shelf root = Spoilage.FoodGroup.ROOT.shelf();
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(5, root));
        assertEquals(Spoilage.Stage.SPOILING, Spoilage.stage(19, root));

        Spoilage.Shelf bread = Spoilage.FoodGroup.BREAD.shelf();
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(3, bread));
        assertEquals(Spoilage.Stage.STALE, Spoilage.stage(500, bread), "bread never rots; it stops at Stale");

        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(10_000, Spoilage.FoodGroup.NEVER.shelf()));
        assertEquals(Spoilage.Stage.GOOD, Spoilage.stage(100, 103, Spoilage.FoodGroup.COOKED.shelf()));
    }

    @Test
    void stagesGiveTheirShareOfNutrients() {
        assertEquals(1.0, Spoilage.Stage.FRESH.quality());
        assertEquals(0.85, Spoilage.Stage.GOOD.quality());
        assertEquals(0.6, Spoilage.Stage.STALE.quality());
        assertEquals(0.3, Spoilage.Stage.SPOILING.quality());
        assertEquals(0.85 * 1.2, Cuisine.mealQuality(Spoilage.Stage.GOOD, 2, food), 1e-9);
    }

    @Test
    void preservingMakesFoodLastLonger() {
        Spoilage.Shelf meat = Spoilage.FoodGroup.RAW_MEAT.shelf();
        assertEquals(15, Spoilage.Preservation.SALTED.apply(meat).rotDays(), 1e-9);
        assertEquals(20, Spoilage.Preservation.SMOKED.apply(meat).rotDays(), 1e-9);
        assertEquals(20, Spoilage.Preservation.DRIED.apply(meat).rotDays(), 1e-9);
        assertEquals(30, Spoilage.Preservation.PICKLED.apply(meat).rotDays(), 1e-9);
        assertTrue(Spoilage.Preservation.CANNED.apply(meat).neverSpoils());
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(4, Spoilage.Preservation.SALTED.apply(meat)));
    }

    @Test
    void storageRatesAgeFoodSlowerOrFaster() {
        assertEquals(106, Spoilage.leaveStorage(100, 10, 0.4), "Root Cellar perk: 40%");
        assertEquals(Spoilage.leaveStorage(100, 10, Spoilage.Storage.COLD_ROOM),
                Spoilage.leaveStorage(100, 10, Spoilage.Storage.COLD_ROOM.rate()));
        assertEquals(95, Spoilage.leaveStorage(100, 10, Spoilage.Storage.HOT));
    }

    @Test
    void lowCaloriesSlowYouDown() {
        assertEquals(0.0, Cuisine.slowdown(0.5, food));
        assertEquals(0.10, Cuisine.slowdown(0.2, food));
        assertEquals(0.25, Cuisine.slowdown(0.05, food));
        assertEquals(0.40, Cuisine.slowdown(0.0, food));
        assertTrue(Cuisine.starveHurtDue(true, 4, food));
        assertFalse(Cuisine.starveHurtDue(true, 3, food));
        assertFalse(Cuisine.starveHurtDue(false, 4, food));
    }

    @Test
    void poisoningFromRawAndSpoiledFood() {
        Food rawFish = new Food("cod", 200, new Nutrients(0, 8, 2, 1), Spoilage.FoodGroup.RAW_FISH.shelf(), FoodTier.RAW, 0.1);
        assertEquals(0.1, Cuisine.poisonChance(rawFish, Spoilage.Stage.FRESH, food));
        assertEquals(food.spoilingPoisonChance(), Cuisine.poisonChance(bread, Spoilage.Stage.SPOILING, food));
        assertEquals(0.0, Cuisine.poisonChance(bread, Spoilage.Stage.STALE, food));
    }

    @Test
    void cookingLevelRaisesQualityGrades() {
        assertEquals(0, Cuisine.rollGrade(1, 0.0, 1.0, food));
        assertEquals(1, Cuisine.rollGrade(10, 0.99, 1.0, food), "Cooking 10: one grade better");
        assertEquals(3.0, Cuisine.expectedGrades(99, food), 1e-9, "Cooking 99: +2 more grades");
        assertEquals(3, Cuisine.rollGrade(99, 0.5, 0.5, food));
        assertEquals(food.maxGrade(), Cuisine.rollGrade(99, 0.5, 0.05, food), "a chance of a perfect dish");
        assertEquals(Cuisine.expectedGrades(99, food), Cuisine.expectedGrades(99, 2.0, food), 1e-9,
                "the skill file's cooking.quality (2 at 99) reads the same as the config's");
        assertEquals(1, Cuisine.rollGrade(99, 0.0, 0.5, 0.5, food), "no flat bonus: only the level's grade");
        // At Cooking 40 the flat bonus is part of a grade, so the roll decides the next one.
        int low = Cuisine.rollGrade(40, 0.99, 1.0, food);
        int high = Cuisine.rollGrade(40, 0.0, 1.0, food);
        assertEquals(1, high - low);
        assertEquals(1.0, Cuisine.gradeQuality(0, food), 1e-9);
        assertEquals(1.3, Cuisine.gradeQuality(3, food), 1e-9);
    }

    @Test
    void kitchenRingsComeWithCookingLevel() {
        assertEquals(3, Cuisine.kitchenRing(1));
        assertEquals(4, Cuisine.kitchenRing(20));
        assertEquals(5, Cuisine.kitchenRing(45));
        assertEquals(6, Cuisine.kitchenRing(70));
    }

    @Test
    void dishesCarryTableEffectsNotSkillBoosts() {
        Cuisine.TableEffectSpec hands = new Cuisine.TableEffectSpec("steady_hands", 10);
        Cuisine.TableEffect e = Cuisine.tableEffect(hands, FoodTier.COMPLEX, 1, 100, food).orElseThrow();
        assertEquals("steady_hands", e.effect());
        assertEquals(100 + 10 * 60 * 20, e.untilTick(), "complex dishes always carry theirs");
        assertTrue(e.active(100));
        assertFalse(e.active(100 + 10 * 60 * 20));
        assertTrue(Cuisine.tableEffect(hands, FoodTier.COOKED, 59, 0, food).isEmpty());
        assertTrue(Cuisine.tableEffect(hands, FoodTier.COOKED, 60, 0, food).isPresent(), "a cooked dish carries one at Cooking 60");
        assertTrue(Cuisine.tableEffect(hands, FoodTier.CAMPFIRE, 99, 0, food).isEmpty());
        assertTrue(Cuisine.tableEffect(null, FoodTier.COMPLEX, 99, 0, food).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new Cuisine.TableEffectSpec(" ", 10));
    }

    @Test
    void signatureDishCarriesItsChosenEffects() {
        List<Cuisine.TableEffect> two = Cuisine.signatureEffects(List.of("keen_nose", "sea_legs", "keen_nose"), 10, FoodTier.COOKED, 100);
        assertEquals(List.of("keen_nose", "sea_legs"), two.stream().map(Cuisine.TableEffect::effect).toList(), "repeats dropped");
        assertEquals(100 + 10 * 60 * 20, two.get(0).untilTick());
        assertTrue(Cuisine.signatureEffects(List.of("keen_nose"), 10, FoodTier.CAMPFIRE, 0).isEmpty(), "campfire food carries none");
    }

    @Test
    void varietyHeartsCountDishesEverEaten() {
        Map<String, FoodTier> eaten = new HashMap<>();
        for (int i = 0; i < 7; i++) eaten.put("cooked" + i, FoodTier.COOKED);
        eaten.put("raw", FoodTier.RAW);
        assertEquals(0.0, Cuisine.varietyHearts(Cuisine.heartPoints(eaten), food));
        eaten.put("cooked7", FoodTier.CAMPFIRE);
        assertEquals(0.5, Cuisine.varietyHearts(Cuisine.heartPoints(eaten), food));
        Map<String, FoodTier> complex = new HashMap<>();
        for (int i = 0; i < 4; i++) complex.put("c" + i, FoodTier.COMPLEX);
        assertEquals(0.5, Cuisine.varietyHearts(Cuisine.heartPoints(complex), food), "a complex dish counts twice");
        assertEquals(10.0, Cuisine.varietyHearts(10_000, food));
    }

    @Test
    void touchingAppliancesJoinOneKitchen() {
        Map<Pos, Set<String>> world = new HashMap<>();
        Pos table = new Pos(0, 64, 0);
        world.put(new Pos(1, 64, 0), Set.of("oven", "heat"));
        world.put(new Pos(2, 64, 1), Set.of("storage"));     // touches the oven at a corner
        world.put(new Pos(-1, 65, 0), Set.of("prep"));
        world.put(new Pos(5, 64, 0), Set.of("pot"));         // not touching anything joined
        Workshop.Layout k = Kitchen.scan(table, world::get, food.maxKitchenBlocks());
        assertEquals(3, k.size());
        assertEquals(Set.of("oven", "heat", "storage", "prep"), k.kinds());
        assertFalse(k.has("pot"));

        assertEquals(Workshop.Verdict.OK, Kitchen.check(k, List.of("oven", "prep"), 3, 1));
        assertEquals(Workshop.Verdict.MISSING_APPLIANCE, Kitchen.check(k, List.of("pot"), 3, 1));
        assertEquals(Set.of("pot"), Kitchen.missing(k, List.of("pot", "oven")));
        assertEquals(Workshop.Verdict.RING_TOO_SMALL, Kitchen.check(k, List.of("oven"), 4, 19));
        assertEquals(Workshop.Verdict.OK, Kitchen.check(k, List.of("oven"), 4, 20));

        Workshop.Layout bare = Kitchen.scan(table, world::get, 1);
        assertTrue(Kitchen.cookSeconds(10, k, food) < Kitchen.cookSeconds(10, bare, food), "a fuller kitchen is faster");
        assertEquals(10, Kitchen.cookSeconds(10, Kitchen.scan(table, p -> null, 8), food), 1e-9);
    }

    @Test
    void savouryIngredientsRaiseTheGrade() {
        assertEquals(1, Cuisine.flavorGrades(1, 2), "half savoury is one grade more");
        assertEquals(1, Cuisine.flavorGrades(3, 3));
        assertEquals(0, Cuisine.flavorGrades(1, 3), "a third savoury is not enough");
        assertEquals(0, Cuisine.flavorGrades(0, 0));
        assertTrue(Cuisine.withFlavor(1, 2, 2, food) > Cuisine.withFlavor(1, 0, 2, food), "the savoury dish grades higher");
        assertEquals(food.maxGrade(), Cuisine.withFlavor(food.maxGrade(), 2, 2, food), "never past the top grade");
    }
}
