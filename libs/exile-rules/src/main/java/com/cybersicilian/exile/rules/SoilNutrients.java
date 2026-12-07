package com.cybersicilian.exile.rules;

/** Immutable, normalized nitrogen, phosphorus and potassium for one soil position. */
public record SoilNutrients(double nitrogen, double phosphorus, double potassium) {
    public static final SoilNutrients FULL = new SoilNutrients(1, 1, 1);
    public static final SoilNutrients EMPTY = new SoilNutrients(0, 0, 0);

    public SoilNutrients {
        if (!valid(nitrogen) || !valid(phosphorus) || !valid(potassium)) {
            throw new IllegalArgumentException("nutrients must be finite values between 0 and 1");
        }
    }

    private static boolean valid(double value) {
        return Double.isFinite(value) && value >= 0 && value <= 1;
    }

    /** The limiting nutrient determines the fraction of potential growth available to a crop. */
    public double growthFactor(SoilNutrients demand) {
        return Math.min(ratio(nitrogen, demand.nitrogen),
                Math.min(ratio(phosphorus, demand.phosphorus), ratio(potassium, demand.potassium)));
    }

    private static double ratio(double available, double demand) {
        return demand == 0 ? 1 : Math.min(1, available / demand);
    }

    /** Remove the crop's demand after a successful growth stage, never going below zero. */
    public SoilNutrients depletedBy(SoilNutrients demand) {
        return new SoilNutrients(Math.max(0, nitrogen - demand.nitrogen),
                Math.max(0, phosphorus - demand.phosphorus), Math.max(0, potassium - demand.potassium));
    }

    /** Apply an amendment, saturating each nutrient at its capacity. */
    public SoilNutrients amendedBy(SoilNutrients amendment) {
        return new SoilNutrients(Math.min(1, nitrogen + amendment.nitrogen),
                Math.min(1, phosphorus + amendment.phosphorus), Math.min(1, potassium + amendment.potassium));
    }

    /**
     * Fallow soil recovering toward its own {@code base} (#2501): each nutrient below the base rises by {@code step}, one
     * above it (an amendment's surplus) sinks by the same, never passing the base.
     */
    public SoilNutrients recoveredToward(SoilNutrients base, double step) {
        if (!(step > 0)) return this;
        return new SoilNutrients(toward(nitrogen, base.nitrogen, step), toward(phosphorus, base.phosphorus, step),
                toward(potassium, base.potassium, step));
    }

    private static double toward(double value, double target, double step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }
}
