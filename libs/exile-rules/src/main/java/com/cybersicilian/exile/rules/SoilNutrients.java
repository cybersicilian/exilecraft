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

    /**
     * Growth odds that ease as the soil empties (#2604): full while every nutrient the crop draws holds at least
     * {@code comfort}, then in proportion to what is left, none once a nutrient is spent. A nutrient the crop does not
     * draw never limits it. {@link #growthFactor} is the cliff this replaces for crops: full pace until one stage's draw.
     */
    public double growthOdds(SoilNutrients demand, SoilNutrients comfort) {
        return Math.min(slope(nitrogen, demand.nitrogen, comfort.nitrogen),
                Math.min(slope(phosphorus, demand.phosphorus, comfort.phosphorus), slope(potassium, demand.potassium, comfort.potassium)));
    }

    private static double slope(double available, double demand, double comfort) {
        return demand == 0 ? 1 : ratio(available, Math.max(demand, comfort));
    }

    /** Each nutrient times {@code k} (0 to 1), as a soil's comfort is a share of its base. */
    public SoilNutrients scaled(double k) {
        double f = Math.clamp(k, 0, 1);
        return new SoilNutrients(nitrogen * f, phosphorus * f, potassium * f);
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
        return recoveredToward(base, step, step);
    }

    /**
     * As {@link #recoveredToward(SoilNutrients, double)}, with drainage (#2604): a nutrient below the base rises by
     * {@code rise}, and an amendment's surplus above it washes out by {@code wash}. A sandy soil drains its surplus away
     * quickly, and a clay holds it.
     */
    public SoilNutrients recoveredToward(SoilNutrients base, double rise, double wash) {
        double up = rise > 0 ? rise : 0, down = wash > 0 ? wash : 0;
        if (up == 0 && down == 0) return this;
        return new SoilNutrients(toward(nitrogen, base.nitrogen, up, down), toward(phosphorus, base.phosphorus, up, down),
                toward(potassium, base.potassium, up, down));
    }

    private static double toward(double value, double target, double rise, double wash) {
        return value < target ? Math.min(target, value + rise) : Math.max(target, value - wash);
    }
}
