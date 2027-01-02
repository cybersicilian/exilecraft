package com.cybersicilian.exile.rules.alchemy;

/**
 * Open the entire vial to a prepared brewer. Experience changes handling, quality,
 * yield and tolerance. A remembered path is portable between characters.
 */
public final class AlchemySkill {
    public static final int[] FOG_RING_LEVELS = {1, 20, 45, 70};
    public static final int PATH_PREVIEW_LEVEL = 10;
    public static final int FINISH_SLOTS = 4;
    /** Highest natural catch bonus available when a path was recorded. */
    static final double CARD_CATCH = 0.5;
    public static final int GRADE_BONUS_LEVEL = 60;
    public static final int MASTERWORK_LEVEL = 99;
    public static final int BASE_TOLERANCE = 3;
    public static final int TOLERANCE_LEVEL = 60;

    private AlchemySkill() {}

    /** Fog rings of the inner map cleared at this level (0 to 4). */
    public static int fogRingsCleared(int level) {
        int n = 0;
        for (int l : FOG_RING_LEVELS) if (level >= l) n++;
        return n;
    }

    public static boolean previewsPath(int level) { return level >= PATH_PREVIEW_LEVEL; }

    /** A real matching reagent must be in reach even when careful work saves it. */
    public static double finishSaving(int level, boolean fourthFinish, int ordinal) {
        double trained = 0.25 * Math.clamp(level - 1, 0, 98) / 98.0;
        if (!fourthFinish) return trained;
        return ordinal == FINISH_SLOTS ? 1.0 : trained + 0.25;
    }

    public static int gradeBonus(int level) { return level >= GRADE_BONUS_LEVEL ? 1 : 0; }

    public static boolean canMasterwork(int level) { return level >= MASTERWORK_LEVEL; }

    /** Draughts that can be active at once. */
    public static int tolerance(int level) { return BASE_TOLERANCE + (level >= TOLERANCE_LEVEL ? 1 : 0); }

    /** Whether one more tolerance-counting draught can be drunk. Stabilised draughts never count. */
    public static boolean canDrink(int activeCounting, int level, boolean stabilised) {
        return stabilised || activeCounting < tolerance(level);
    }

    /**
     * Who is steering: the skill level, the perks that change steering (Steersman: Steady Paddle; Brewer: Compound
     * Lore) and the two flat bonuses of Alchemy level (#744): {@code catchBonus} ({@code alchemy.catch_radius}, up to
     * +50% at 99) widens every node's catch, the only thing that does (#98: it replaced a step at level 30), {@code strength} ({@code alchemy.brew_strength})
     * grades each landing as if it fell that share nearer the node's centre and makes the brew last that share longer
     * ({@link #lasting}). Two Cauldron perks (#2421): {@code curdleWard} (Curdle Ward) lets the brew pass through the
     * first curdle patch it enters unspoiled, and {@code wideCentre} (Dead Centre) grades any landing inside a node's
     * dead-centre ring as perfect. Fixed for a brew so a replay of its steps gives the same result.
     */
    public record Brewer(int level, boolean steadyPaddle, boolean compoundLore, double catchBonus,
                         double strength, boolean curdleWard, boolean wideCentre, int recordedLimit) {
        public Brewer(int level, boolean steadyPaddle, boolean compoundLore, double catchBonus,
                      double strength, boolean curdleWard, boolean wideCentre) {
            this(level, steadyPaddle, compoundLore, catchBonus, strength, curdleWard, wideCentre, 0);
        }

        public Brewer {
            catchBonus = Math.max(0, catchBonus);
            strength = Math.max(0, Math.min(1, strength));
        }

        /** Without the Cauldron perks. */
        public Brewer(int level, boolean steadyPaddle, boolean compoundLore, double catchBonus, double strength) {
            this(level, steadyPaddle, compoundLore, catchBonus, strength, false, false);
        }

        /** No flat bonuses: a brewer from before #744, or a test's. */
        public Brewer(int level, boolean steadyPaddle, boolean compoundLore) {
            this(level, steadyPaddle, compoundLore, 0, 0);
        }

        public static Brewer of(int level) { return new Brewer(level, false, false); }

        /** Multiplier on every node's catch radius. */
        public double catchMultiplier() { return 1 + catchBonus; }

        /** The accuracy a landing grades at: {@code strength} of the way from where it fell to the dead centre. */
        public double gradeAccuracy(double accuracy) { return accuracy + strength * (1 - accuracy); }

        /** How much longer this brewer's brews last: 1 plus {@code strength} (Ian, 30 Nov: stronger and longer). */
        public double lasting() { return 1 + strength; }

        public double stirStep(AlchemyConfig cfg) { return steadyPaddle ? cfg.fineStirStep() : cfg.stirStep(); }

        public int maxEffects(AlchemyConfig cfg) {
            int full = Math.max(cfg.maxEffects(), cfg.compoundLoreEffects());
            return recordedLimit > 0 ? Math.min(recordedLimit, full) : full;
        }

        /** Replay the route, retaining the current maker's grade, yield, strength and duration. */
        Brewer trace(double catchAt, int limit) {
            return new Brewer(level, steadyPaddle, compoundLore, catchAt, strength, true, wideCentre, limit);
        }

        /** Each extra effect adds ten percent to duration with Compound Lore. */
        double lasting(int effects) {
            return lasting() * (1 + (compoundLore ? Math.max(0, effects - 1) * 0.10 : 0));
        }
    }
}
