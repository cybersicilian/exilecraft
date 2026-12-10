package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The small rules of eating and cooking (Design tab: Calories and cuisine; food tab: The four tiers, Food-variety
 * hearts; Skills and perks tab: Cooking). Numbers come from {@link FoodConfig}.
 */
public final class Cuisine {
    private Cuisine() {}

    // ---- Calories ------------------------------------------------------------------------------------------

    /** "Low calories slow you down": the movement speed share lost at this reserve fill (0 when well fed). */
    public static double slowdown(double fraction, FoodConfig cfg) {
        double slow = 0;
        for (int i = 0; i < cfg.slowBelow().length; i++) {
            double t = cfg.slowBelow()[i];
            boolean below = t <= 0 ? fraction <= 0 : fraction < t;
            if (below) slow = Math.max(slow, cfg.slowBy()[i]);
        }
        return slow;
    }

    /** Whether a starvation hurt is due: at zero calories, once every interval. */
    public static boolean starveHurtDue(boolean empty, long secondsStarving, FoodConfig cfg) {
        return empty && secondsStarving > 0 && secondsStarving % cfg.starveIntervalSeconds() == 0;
    }

    // ---- Eating --------------------------------------------------------------------------------------------

    /** The quality a meal enters the stomach at: its spoilage stage's share times its dish quality. */
    public static double mealQuality(Spoilage.Stage stage, int grade, FoodConfig cfg) {
        return stage.quality() * gradeQuality(grade, cfg);
    }

    /**
     * As above, for a diner whose species relishes the food or can't stomach it ({@link Tastes}, #1791): the quality
     * times the taste's share, so a relished meal counts for a little more in the stomach and a disliked one for less.
     */
    public static double mealQuality(Spoilage.Stage stage, int grade, Tastes.Taste taste, FoodConfig cfg) {
        return mealQuality(stage, grade, cfg) * (taste == null ? 1.0 : taste.factor());
    }

    /** The chance a meal gives food poisoning: the food's own (raw meat, fish), or the Spoiling chance, whichever is higher. */
    public static double poisonChance(Food food, Spoilage.Stage stage, FoodConfig cfg) {
        double spoiled = stage.ordinal() >= Spoilage.Stage.SPOILING.ordinal() ? cfg.spoilingPoisonChance() : 0;
        return Math.max(food.poisonChance(), spoiled);
    }

    // ---- Cooking quality -----------------------------------------------------------------------------------

    /**
     * The quality grades a cook's Cooking level gives on average: one at Cooking 10, plus the flat bonus that grows
     * to +2 at 99. The cook's own Cooking level only: nothing boosts it. (A signature dish is no grade better: it
     * carries its cook's chosen table effects instead, {@link #signatureEffects}, #1822.)
     */
    public static double expectedGrades(int cookingLevel, FoodConfig cfg) {
        return expectedGrades(cookingLevel, FlatBonus.at(cfg.gradesAt99(), cookingLevel), cfg);
    }

    /** As above, with the flat bonus already read ({@code flatGrades}: the skill file's {@code cooking.quality}). */
    public static double expectedGrades(int cookingLevel, double flatGrades, FoodConfig cfg) {
        double g = cookingLevel >= cfg.gradeLevel() ? 1 : 0;
        g += flatGrades;
        return g;
    }

    /**
     * Rolls a dish's grade: the whole grades always, the fraction as a chance of one more. At Cooking 99 a dish
     * also has a chance to be perfect (the top grade). {@code roll} and {@code perfectRoll} are uniform in [0, 1).
     */
    public static int rollGrade(int cookingLevel, double roll, double perfectRoll, FoodConfig cfg) {
        return rollGrade(cookingLevel, FlatBonus.at(cfg.gradesAt99(), cookingLevel), roll, perfectRoll, cfg);
    }

    /** As above, with the flat bonus already read (the skill file's {@code cooking.quality}, so there is one source). */
    public static int rollGrade(int cookingLevel, double flatGrades, double roll, double perfectRoll, FoodConfig cfg) {
        if (cookingLevel >= XpCurve.MAX_LEVEL && perfectRoll < cfg.perfectChanceAt99()) return cfg.maxGrade();
        double g = expectedGrades(cookingLevel, flatGrades, cfg);
        int whole = (int) Math.floor(g);
        if (roll < g - whole) whole++;
        return Math.max(0, Math.min(cfg.maxGrade(), whole));
    }

    /**
     * Better taste raises a dish's quality (#1014, design doc 05): one grade more when at least half the ingredients
     * that went in are savoury (a crop showing Exile Genomics' savoury flavor gene), none otherwise.
     */
    public static int flavorGrades(int savoury, int ingredients) {
        return savoury > 0 && savoury * 2 >= ingredients ? 1 : 0;
    }

    /** A rolled grade with the ingredients' flavor added, still at most the top grade. */
    public static int withFlavor(int grade, int savoury, int ingredients, FoodConfig cfg) {
        return Math.max(0, Math.min(cfg.maxGrade(), grade + flavorGrades(savoury, ingredients)));
    }

    /** "More nutrients from the same ingredients": a dish's nutrient share at a grade (1.0 at grade 0). */
    public static double gradeQuality(int grade, FoodConfig cfg) {
        return 1.0 + cfg.nutrientsPerGrade() * Math.max(0, Math.min(cfg.maxGrade(), grade));
    }

    /** The kitchen grid ring a cook's Cooking level reaches. */
    public static int kitchenRing(int baseCookingLevel) { return SkillRules.ringCap(baseCookingLevel); }

    // ---- Table effects -------------------------------------------------------------------------------------

    /**
     * A dish's table effect as the food table gives it: a work verb such as "steady_hands" (no wobble in the forging
     * game), "green_thumb", "taut_line", "warm_belly", "sure_foot" or "keen_nose", or a kitchen's own (#2191:
     * "stone_brow", "grave_blood", "sea_legs", "bee_friend", "thorn_walk", "strong_gut"), for so many minutes.
     */
    public record TableEffectSpec(String effect, double minutes) {
        public TableEffectSpec {
            if (effect == null || effect.isBlank()) throw new IllegalArgumentException("a table effect needs an id");
            minutes = Math.max(0, minutes);
        }
    }

    /** An active table effect on a diner, until {@code untilTick} (game time). */
    public record TableEffect(String effect, long untilTick) {
        public boolean active(long nowTick) { return untilTick > nowTick; }
    }

    /**
     * The table effect eating a dish gives (Skills and perks tab: dishes carry table effects, never skill boosts).
     * Complex dishes always carry theirs; a cooked dish carries it once its cook has Cooking 60; campfire and raw
     * food never do.
     */
    public static Optional<TableEffect> tableEffect(TableEffectSpec spec, FoodTier tier, int cookLevel, long nowTick,
                                                    FoodConfig cfg) {
        if (spec == null) return Optional.empty();
        boolean carries = tier == FoodTier.COMPLEX || (tier == FoodTier.COOKED && cookLevel >= cfg.tableEffectLevel());
        if (!carries) return Optional.empty();
        return Optional.of(new TableEffect(spec.effect(), nowTick + Math.round(spec.minutes() * 60 * 20)));
    }

    /** Minutes a signature dish's effects last when its food row names no table effect of its own (#1822). */
    public static final double SIGNATURE_MINUTES = 10;

    /**
     * A signature dish's table effects (#1822): every effect its cook chose (one for Signature Dish, two for Master
     * Chef), each for {@code minutes}. A cooked or complex dish carries them whatever its cook's level (the perk is
     * the reason it carries); campfire and raw food never do. Blank and repeated ids are dropped.
     */
    public static List<TableEffect> signatureEffects(List<String> effects, double minutes, FoodTier tier, long nowTick) {
        if (tier != FoodTier.COOKED && tier != FoodTier.COMPLEX) return List.of();
        long until = nowTick + Math.round(Math.max(0, minutes) * 60 * 20);
        return effects.stream().filter(e -> e != null && !e.isBlank()).distinct().map(e -> new TableEffect(e, until)).toList();
    }

    // ---- Variety hearts ------------------------------------------------------------------------------------

    /** Points from every distinct dish ever eaten: campfire and cooked 1, complex 2, raw 0. */
    public static int heartPoints(Map<String, FoodTier> eatenEver) {
        int p = 0;
        for (FoodTier t : eatenEver.values()) p += t.heartPoints();
        return p;
    }

    /** Extra hearts from variety: half a heart per 8 points, up to 10 hearts. */
    public static double varietyHearts(int points, FoodConfig cfg) {
        double h = (points / cfg.heartPointsPerHalfHeart()) * 0.5;
        return Math.min(cfg.maxVarietyHearts(), h);
    }

    /** Cooking XP for a dish: the recipe's own when it gives one, else the tier default. */
    public static double cookingXp(Double recipeXp, FoodTier tier, FoodConfig cfg) {
        return recipeXp != null && recipeXp > 0 ? recipeXp : cfg.xpFor(tier);
    }
}
