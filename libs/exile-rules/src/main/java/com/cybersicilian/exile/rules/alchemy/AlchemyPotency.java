package com.cybersicilian.exile.rules.alchemy;

/**
 * Strength by distance and grade (Alchemy tab, the map; "Potency"). Landing near a node's centre makes a strong brew,
 * the edge a weak one: grade III, II or I by accuracy. Alchemy 60 adds a grade, Concentrated adds one, capped at the
 * config's maximum. A grade raises the effect's magnitude; finishes scale magnitude and duration; a masterwork
 * doubles duration; the brewer's {@code alchemy.brew_strength} lengthens it ({@code lasting}).
 */
public final class AlchemyPotency {
    private AlchemyPotency() {}

    /** Grade from landing accuracy alone: I, II or III. */
    public static int baseGrade(double accuracy, AlchemyConfig cfg) {
        if (accuracy >= cfg.gradeStrong()) return 3;
        if (accuracy >= cfg.gradeGood()) return 2;
        return 1;
    }

    /** The grade with the Alchemy 60 bonus and any finish grade change, capped. */
    public static int grade(double accuracy, int level, int finishDelta, AlchemyConfig cfg) {
        int g = baseGrade(accuracy, cfg) + AlchemySkill.gradeBonus(level) + finishDelta;
        return Math.max(1, Math.min(cfg.maxGrade(), g));
    }

    /** Adds a finish's grade change to a bottled grade, capped. */
    public static int regrade(int grade, int delta, AlchemyConfig cfg) {
        return Math.max(1, Math.min(cfg.maxGrade(), grade + delta));
    }

    /** An effect's magnitude: its grade I value, raised per grade, times the finishes' strength. */
    public static double magnitude(double base, int grade, double strengthMult, AlchemyConfig cfg) {
        return base * (1 + cfg.potencyPerGrade() * (grade - 1)) * strengthMult;
    }

    /** A status-effect amplifier (0 for grade I) after the finishes' strength; never below 0. */
    public static int amplifier(int grade, double strengthMult) {
        return Math.max(0, (int) Math.round(grade * strengthMult) - 1);
    }

    /** Duration in ticks (20 a second). */
    public static int durationTicks(double baseSeconds, double durationMult, boolean masterwork, AlchemyConfig cfg) {
        return durationTicks(baseSeconds, durationMult, masterwork, 1, cfg);
    }

    /** Duration in ticks, lengthened by the brewer's skill ({@link AlchemyBrew#lasting}, never below 1). */
    public static int durationTicks(double baseSeconds, double durationMult, boolean masterwork, double lasting,
                                    AlchemyConfig cfg) {
        double s = baseSeconds * durationMult * (masterwork ? cfg.masterworkDuration() : 1) * Math.max(1, lasting);
        return (int) Math.max(1, Math.round(s * 20));
    }

    /** Flask charges after finishes; a flask always keeps at least one. */
    public static int charges(int base, int delta) { return Math.max(1, base + delta); }

    /** Coating hits: more per grade, times the finishes' hit multiplier. */
    public static int hits(int base, int grade, double hitsMult, AlchemyConfig cfg) {
        return (int) Math.max(1, Math.round(base * (1 + cfg.potencyPerGrade() * (grade - 1)) * hitsMult));
    }
}
