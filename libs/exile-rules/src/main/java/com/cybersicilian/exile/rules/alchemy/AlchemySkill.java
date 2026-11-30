package com.cybersicilian.exile.rules.alchemy;

/**
 * How the Alchemy skill shows up at the cauldron (Skills and perks tab, Alchemy unlocks; Alchemy tab, "The Alchemy
 * skill"): fog rings clear at 1, 20, 45 and 70; the cauldron previews a ground ingredient's path at 10; nodes catch
 * the marker from 25% farther at 30; finishing slots at 1, 45 and 85; one grade stronger and a fourth draught at
 * 60; a dead-centre landing makes a masterwork at 99.
 */
public final class AlchemySkill {
    public static final int[] FOG_RING_LEVELS = {1, 20, 45, 70};
    public static final int PATH_PREVIEW_LEVEL = 10;
    public static final int WIDER_CATCH_LEVEL = 30;
    public static final double WIDER_CATCH_BONUS = 0.25;
    /** The Steersman branch's Wide Nodes perk: another 25%. */
    public static final double WIDE_NODES_BONUS = 0.25;
    public static final int[] FINISH_SLOT_LEVELS = {1, 45, 85};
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

    /** Multiplier on every node's catch radius. */
    public static double catchMultiplier(int level, boolean wideNodes) {
        return 1 + (level >= WIDER_CATCH_LEVEL ? WIDER_CATCH_BONUS : 0) + (wideNodes ? WIDE_NODES_BONUS : 0);
    }

    /** Finishing slots on a vial; the Finisher capstone adds a fourth. */
    public static int finishingSlots(int level, boolean finisherCapstone) {
        int n = 0;
        for (int l : FINISH_SLOT_LEVELS) if (level >= l) n++;
        return Math.max(1, n) + (finisherCapstone ? 1 : 0);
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
     * Who is steering: the skill level, the perks that change steering (Steersman: Steady Paddle, Wide Nodes;
     * Brewer: Compound Lore) and the two flat bonuses of Alchemy level (#744): {@code catchBonus}
     * ({@code alchemy.catch_radius}) widens every node's catch, {@code strength} ({@code alchemy.brew_strength})
     * grades each landing as if it fell that share nearer the node's centre and makes the brew last that share longer
     * ({@link #lasting}). Fixed for a brew so a replay of its steps gives the same result.
     */
    public record Brewer(int level, boolean steadyPaddle, boolean wideNodes, boolean compoundLore, double catchBonus,
                         double strength) {
        public Brewer {
            catchBonus = Math.max(0, catchBonus);
            strength = Math.max(0, Math.min(1, strength));
        }

        /** No flat bonuses: a brewer from before #744, or a test's. */
        public Brewer(int level, boolean steadyPaddle, boolean wideNodes, boolean compoundLore) {
            this(level, steadyPaddle, wideNodes, compoundLore, 0, 0);
        }

        public static Brewer of(int level) { return new Brewer(level, false, false, false); }

        public double catchMultiplier() { return AlchemySkill.catchMultiplier(level, wideNodes) + catchBonus; }

        /** The accuracy a landing grades at: {@code strength} of the way from where it fell to the dead centre. */
        public double gradeAccuracy(double accuracy) { return accuracy + strength * (1 - accuracy); }

        /** How much longer this brewer's brews last: 1 plus {@code strength} (Ian, 30 Nov: stronger and longer). */
        public double lasting() { return 1 + strength; }

        public double stirStep(AlchemyConfig cfg) { return steadyPaddle ? cfg.fineStirStep() : cfg.stirStep(); }

        public int maxEffects(AlchemyConfig cfg) { return compoundLore ? cfg.compoundLoreEffects() : cfg.maxEffects(); }
    }
}
