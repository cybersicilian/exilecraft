package com.cybersicilian.exile.rules.boss;

/**
 * Lee, the Gale Orrery's lever (#1130, {@code docs/bosses/08-gale-orrery.md}). The lever is a condition: <b>you are in
 * lee when the wind's ray to you is blocked</b>, a short ray cast upwind from your chest that hits something solid
 * (a crag, a wall you built, a sail, a planet, the boss, a friend). The boss casts the ray; this rule turns lee,
 * bracing and weight into how hard a gust shoves you.
 *
 * <p>Crouching on the ground braces ({@link #BRACED} of the shove) unless the gust ignores bracing; lee lets through
 * {@link #IN_LEE}; braced in lee, nothing. Knockback resistance (heavy armour, an anchoring draught) takes off its
 * share, up to {@link #MAX_WEIGHT}, so weight helps but never pins you as well as shelter does.
 */
public final class Lee {
    /** How far upwind the ray looks, in blocks. */
    public static final double RAY = 3.0;
    public static final double BRACED = 0.3;
    public static final double IN_LEE = 0.1;
    public static final double MAX_WEIGHT = 0.8;

    private Lee() {
    }

    /** The share of a gust's shove that reaches a player. */
    public static double shove(boolean braced, boolean inLee, boolean ignoresBrace, double knockbackResistance) {
        boolean brace = braced && !ignoresBrace;
        if (brace && inLee) {
            return 0.0;
        }
        double share = inLee ? IN_LEE : brace ? BRACED : 1.0;
        double weight = Math.max(0.0, Math.min(MAX_WEIGHT, knockbackResistance));
        return share * (1.0 - weight);
    }
}
