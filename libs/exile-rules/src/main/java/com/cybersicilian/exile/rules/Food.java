package com.cybersicilian.exile.rules;

/**
 * One food's profile, from the pack's one food table (Design tab: Calories and cuisine; food tab: Dishes by tier,
 * Preservation and storage): calories and the four nutrients per serving, its shelf life, its tier, and its chance
 * of food poisoning when eaten (raw meat and fish).
 */
public record Food(String id, int calories, Nutrients nutrients, Spoilage.Shelf shelf, FoodTier tier, double poisonChance) {
    public Food {
        if (calories < 0) throw new IllegalArgumentException("calories must be >= 0");
        if (shelf == null) shelf = Spoilage.Shelf.NEVER;
        if (tier == null) tier = FoodTier.RAW;
    }

    /** The old form: a raw food that is rotten at {@code spoilDays} (0 never spoils). */
    public Food(String id, int calories, Nutrients nutrients, double spoilDays) {
        this(id, calories, nutrients, Spoilage.Shelf.ofRotDays(spoilDays), FoodTier.RAW, 0);
    }

    public Food(String id, int calories, Nutrients nutrients, Spoilage.Shelf shelf, FoodTier tier) {
        this(id, calories, nutrients, shelf, tier, 0);
    }

    /** One use of a food with a known number of bites. Use the pre-use index so even the last calorie is paid. */
    public Food bite(int index, int count) {
        if (index < 0 || index >= count) throw new IllegalArgumentException("bite outside serving");
        if (count == 1) return this;
        long before = (long) index * calories / count;
        long after = (long) (index + 1) * calories / count;
        return new Food(id, (int) (after - before), nutrients.times(1.0 / count), shelf, tier, poisonChance / count);
    }

    /** Only calories are banked on stopping. The stomach, variety and table effects register once on finishing. */
    public int firstHalfCalories() { return calories / 2; }

    public Food remainder() {
        return new Food(id, calories - firstHalfCalories(), nutrients, shelf, tier, poisonChance);
    }

    /** Days until rotten (0 when it never spoils). */
    public double spoilDays() { return shelf.rotDays(); }

    /** A fresh-to-spoiled factor in [0, 1]: 1 when fresh, 0 when spoiled. Quality falls linearly. */
    public static double freshness(double ageDays, double spoilDays) {
        if (spoilDays <= 0) return 1.0;
        return Math.max(0.0, 1.0 - ageDays / spoilDays);
    }
}
