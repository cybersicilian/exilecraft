package com.cybersicilian.exile.rules;

/** The calorie reserve that work spends and eating refills (design bible: Calories and cuisine). */
public final class CalorieReserve {
    private final int max;
    private double calories;
    private double burn = 1;

    public CalorieReserve(int max, double calories) {
        this.max = max;
        this.calories = Math.max(0, Math.min(max, calories));
    }

    public int max() { return max; }

    public double calories() { return calories; }

    public boolean empty() { return calories <= 0; }

    /** How fast this body burns, against a Human's 1: every cost is scaled by it. Set anew while play goes on, never saved. */
    public void setBurn(double burn) { this.burn = Math.max(0, burn); }

    /** Cost after this body's burn modifier, before checking the available reserve. */
    public double scaledCost(double base) { return base * burn; }

    /** Spends {@code cost} calories if there are enough; returns whether the work happened. */
    public boolean trySpend(double cost) {
        double due = scaledCost(cost);
        if (due <= 0) return true;
        if (calories < due) return false;
        calories -= due;
        return true;
    }

    /** Spends what it can (movement drains even when low); returns what was actually spent. */
    public double drain(double cost) {
        double spent = Math.min(calories, Math.max(0, scaledCost(cost)));
        calories -= spent;
        return spent;
    }

    /** Adds eaten calories; returns how many fit (the rest are wasted, as overeating is in Eco). */
    public double eat(double add) {
        double fit = Math.min(max - calories, Math.max(0, add));
        calories += fit;
        return fit;
    }

    /** 0..1 fill, for the HUD and for "low calories slow you down". */
    public double fraction() { return max == 0 ? 0 : calories / max; }
}
