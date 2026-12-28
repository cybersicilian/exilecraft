package com.cybersicilian.exile.rules;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * The recent meals, weighted by calories, and the meals half of the XP multiplier: density x balance x variety
 * (design bible: Calories and cuisine; MCEco's calorie-weighted balance). A serving's nutrients are multiplied by its
 * tier's density (food tab: The four tiers) and by its quality, and a food already in the window counts for less
 * each time it is eaten again. Only dishes (campfire, cooked, complex) count towards the variety bonus.
 */
public final class Stomach {
    public record Entry(String foodId, double calories, Nutrients nutrients, FoodTier tier) {
        public Entry {
            if (tier == null) tier = FoodTier.RAW;
        }

        public Entry(String foodId, double calories, Nutrients nutrients) { this(foodId, calories, nutrients, FoodTier.RAW); }
    }

    private final RulesConfig cfg;
    private final FoodConfig food;
    private final UnaryOperator<String> family;
    private final Deque<Entry> entries = new ArrayDeque<>();

    public Stomach(RulesConfig cfg) { this(cfg, FoodConfig.DEFAULTS); }

    public Stomach(RulesConfig cfg, FoodConfig food) {
        this(cfg, food, UnaryOperator.identity());
    }

    public Stomach(RulesConfig cfg, FoodConfig food, UnaryOperator<String> family) {
        this.family = family;
        this.cfg = cfg;
        this.food = food;
    }

    public Iterable<Entry> entries() { return entries; }

    /** How much a new serving of {@code foodId} counts for, given the servings of it already in the window. */
    public double repeatFactor(String foodId) {
        String dish = family.apply(foodId);
        long earlier = entries.stream().filter(e -> family.apply(e.foodId()).equals(dish)).count();
        return Math.max(food.repeatFloor(), 1.0 - food.repeatStep() * earlier);
    }

    /**
     * Records an eaten food at {@code quality} (freshness times dish quality, 0..1+) and trims old meals. The
     * recorded nutrients are the food's times its tier density, its quality and the repeat factor.
     */
    public void eat(Food food, double quality) {
        double k = Math.max(0, quality) * food.tier().density() * repeatFactor(food.id());
        entries.addLast(new Entry(food.id(), food.calories(), food.nutrients().times(k), food.tier()));
        double total = entries.stream().mapToDouble(Entry::calories).sum();
        Iterator<Entry> it = entries.iterator();
        while (total > cfg.stomachWindowCalories() && entries.size() > 1 && it.hasNext()) {
            Entry first = it.next();
            total -= first.calories();
            it.remove();
        }
    }

    public void restore(Entry e) { entries.addLast(e); }

    public double totalCalories() {
        return entries.stream().mapToDouble(Entry::calories).sum();
    }

    /** The calorie-weighted average of the eaten foods' nutrients (Eco's stomach average). */
    public Nutrients average() {
        double cal = totalCalories();
        if (cal <= 0) return Nutrients.ZERO;
        Nutrients sum = Nutrients.ZERO;
        for (Entry e : entries) sum = sum.plus(e.nutrients().times(e.calories()));
        return sum.times(1.0 / cal);
    }

    /** Nutrient density in 0..1. */
    public double density() {
        return Math.min(1.0, average().total() / cfg.densityCap());
    }

    /** Balance factor in 1..maxBalance, from Simpson's diversity of the four nutrient shares. */
    public double balance() {
        double[] n = average().asArray();
        double total = 0;
        for (double v : n) total += v;
        if (total <= 0) return 1.0;
        double sumSq = 0;
        for (double v : n) sumSq += (v / total) * (v / total);
        double diversity = 1.0 / sumSq;            // 1 (one nutrient) .. 4 (all even)
        double norm = (diversity - 1.0) / 3.0;    // 0 .. 1
        return 1.0 + (cfg.maxBalance() - 1.0) * norm;
    }

    /** Variety factor: each distinct dish with enough calories in the window adds a bonus, up to a cap. Raw food never counts. */
    public double variety() {
        Map<String, Double> byFood = new HashMap<>();
        for (Entry e : entries) if (e.tier().isDish()) byFood.merge(family.apply(e.foodId()), e.calories(), Double::sum);
        long distinct = byFood.values().stream().filter(c -> c >= cfg.varietyMinCalories()).count();
        long counted = Math.max(0, Math.min(distinct, cfg.varietyMaxDishes()) - 1);
        return 1.0 + cfg.varietyPerDish() * counted;
    }

    /** The meals multiplier, clamped to [mealsMin, mealsMax]. An empty stomach gives the minimum. */
    public double mealsMultiplier() {
        if (entries.isEmpty()) return cfg.mealsMin();
        double raw = (0.5 + density()) * balance() * variety();
        return Math.max(cfg.mealsMin(), Math.min(cfg.mealsMax(), raw));
    }
}
