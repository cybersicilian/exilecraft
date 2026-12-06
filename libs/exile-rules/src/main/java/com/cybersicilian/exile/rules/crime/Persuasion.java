package com.cybersicilian.exile.rules.crime;

/**
 * Talking someone out of reporting you, or a guard out of taking you in (docs/crime/README.md, docs/crime/talk.md): a
 * bribe (Bribery), a threat (Intimidation) or a story (Lying). One roll each, read at the moment the player picks it in
 * the talk box. Pure. Lane 4 (talk) owns the numbers; the watch (lane 2) calls the same rules for guards.
 */
public final class Persuasion {
    /** The three ways to make a witness or a guard forget. */
    public enum Approach { BRIBE, INTIMIDATE, LIE }

    /** Regard a threat costs with the one threatened, worked or not, before Intimidation's softening. */
    public static final int THREAT_REGARD = 15;
    /** Regard spent when a trusted witness keeps quiet as a favour. */
    public static final int FAVOUR_REGARD = 10;
    /** Regard won back by handing stolen goods back to their owner. */
    public static final int RETURN_REGARD = 10;
    /** Chance a threat gains in the dark (Intimidation's Knuckle Crack). */
    public static final double DARK_THREAT = 0.10;
    /** What is left of a witness's certainty when a friend of yours vouches for you (Lying's Alibi). */
    public static final double ALIBI = 0.5;
    /** Copper to make amends for each point of regard lost. */
    public static final long AMENDS_PER_REGARD = 4;

    private Persuasion() {}

    /**
     * The chance {@code approach} works, 0.05 to 0.95.
     *
     * @param skillLevel   the player's level in the approach's skill (bribery, intimidation, lying), 0 to 99
     * @param skillBonus   the skill's own bonus stat for the chance (e.g. {@code bribery.chance_bribe_taken}), 0 to 1
     * @param noticed      how clearly the witness saw it ({@code Sight.noticed}), 0 to 1; a lie works worse the clearer
     * @param relationship the person's feeling toward the player, -100 to 100
     * @param severity     the crime's severity, 1 to 5 (graver crimes are harder to forget)
     * @param guard        true for a guard, who is harder to sway than a witness
     */
    public static double chance(Approach approach, int skillLevel, double skillBonus, double noticed, int relationship,
                                int severity, boolean guard) {
        double base = switch (approach) {
            case BRIBE -> 0.55;
            case INTIMIDATE -> 0.40;
            case LIE -> 0.45 - 0.35 * clamp01(noticed);
        };
        double skill = clamp(skillLevel, 0, 99) / 99.0 * 0.35;
        double regard = clamp(relationship, -100, 100) / 100.0 * (approach == Approach.INTIMIDATE ? -0.10 : 0.15);
        double grave = (clamp(severity, 1, 5) - 1) * 0.07;
        double p = base + skill + regard + clamp01(skillBonus) - grave - (guard ? 0.15 : 0);
        return Math.max(0.05, Math.min(0.95, p));
    }

    /** What a bribe costs, in copper: {@code baseCopper} (a fine, or the goods' worth) less the skill's discount. */
    public static long bribeCost(long baseCopper, int skillLevel, double costBonus) {
        double discount = clamp(skillLevel, 0, 99) / 99.0 * 0.25 + clamp01(costBonus);
        return Math.max(1, Math.round(Math.max(0, baseCopper) * Math.max(0.2, 1 - discount)));
    }

    /**
     * What a witness asks to forget, in copper, before the skill's discount ({@link #bribeCost}): ten times the
     * severity squared (10 for a trespass, 250 for a murder) and half the worth of what was taken.
     */
    public static long witnessPrice(long valueCopper, int severity) {
        long s = Math.round(clamp(severity, 1, 5));
        return s * s * 10 + Math.max(0, valueCopper) / 2;
    }

    /**
     * Heat a failed attempt adds at once, since the witness tells of it too: 1 for a refused bribe or a threat shrugged
     * off, the crime's severity for a lie caught out; less {@code softening} (Lying's {@code lying.mark_lie_fails}).
     */
    public static int failHeat(Approach approach, int severity, double softening) {
        long base = approach == Approach.LIE ? Math.round(clamp(severity, 1, 5)) : 1;
        return (int) Math.round(base * (1 - clamp01(softening)));
    }

    /** Regard a threat costs, worked or not, less {@code softening} (Intimidation's {@code standing_lost_threats}). */
    public static int threatRegard(double softening) {
        return (int) Math.round(THREAT_REGARD * (1 - clamp01(softening)));
    }

    /** What making amends costs, in copper, for {@code regardLost} points of regard (at least 1). */
    public static long amendsCost(int regardLost) {
        return Math.max(1, regardLost) * AMENDS_PER_REGARD;
    }

    /** A chance as a whole percent, 0 to 100, for the button. */
    public static int percent(double chance) {
        return (int) Math.round(clamp01(chance) * 100);
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
