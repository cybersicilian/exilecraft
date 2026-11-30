package com.cybersicilian.exile.rules.body;

import com.cybersicilian.exile.rules.FoodTier;

/**
 * Hygiene (DESIGN-CALLS: Hygiene, #773/#855): no meter, one state, grimy. Dirty work makes you grimy and washing
 * clears it. While grimy, food eaten from the hand (raw or campfire tier) adds to the food-poisoning chance, townsfolk
 * charge more, and they refuse service only when you are grimy and sick. Draft numbers (rule 10).
 */
public final class Hygiene {
    private Hygiene() {}

    /** Added to a hand meal's poisoning chance while grimy. */
    public static final double GRIMY_POISON = 0.15;
    /** Townsfolk prices while grimy. */
    public static final double GRIMY_PRICE = 1.2;

    /** Whether a meal of this tier is eaten from the hand (dirty hands touch it): raw or campfire food. */
    public static boolean handFood(FoodTier tier) { return tier == FoodTier.RAW || tier == FoodTier.CAMPFIRE; }

    /** A meal's poisoning chance with dirty hands: grimy hand food adds {@link #GRIMY_POISON}, capped at 1. */
    public static double poisonChance(double base, FoodTier tier, boolean grimy) {
        return grimy && handFood(tier) ? Math.min(1.0, base + GRIMY_POISON) : base;
    }

    /** What townsfolk charge, as a multiplier on the price. */
    public static double priceFactor(boolean grimy) { return grimy ? GRIMY_PRICE : 1.0; }

    /** Townsfolk turn you away only when you are grimy and sick. */
    public static boolean refusesService(boolean grimy, boolean sick) { return grimy && sick; }
}
