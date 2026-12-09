package com.cybersicilian.exile.rules.sense;

/**
 * How well the HUD reads, by skill (Ian, 2026-12-03: "The top bar compass should evolve with the Navigation skill, of
 * course, and fidelity about your health, hunger, stamina, and mana should evolve with the Self Awareness skill";
 * docs/progression/skills-niche-12.md). Pure rules: the HUD asks these with a level and draws what they say.
 *
 * <p><b>Navigation</b> sharpens the compass bar. Below {@link #WAYMARKS} the card shows the four cardinals and drifts
 * a few degrees about the true heading; at {@link #WAYMARKS} the half-points and the places you have found join it; at
 * {@link #STEADY} the drift is gone and a tick stands every 15 degrees; at {@link #NEAR_FAR} a place's pip is brighter
 * the nearer it is; at {@link #LODESTONE} the card holds north in every world.
 *
 * <p><b>Self Awareness</b> sharpens the four vitals (health, calories, stamina, mana). A bar reads in quarters, then
 * eighths at {@link #FINER}, sixteenths at {@link #CLOSE}, exactly at {@link #EXACT}; at {@link #SECOND_NATURE} it also
 * marks where it is heading. A felt reading rounds up, so a bar with anything left never reads empty; the warning a
 * low bar gives is the true value's, not the felt one.
 */
public final class Fidelity {
    /** Navigation's fixed unlocks. */
    public static final int WAYMARKS = 20, STEADY = 45, NEAR_FAR = 70, LODESTONE = 99;
    /** Self Awareness's fixed unlocks. */
    public static final int FINER = 20, CLOSE = 45, EXACT = 70, SECOND_NATURE = 99;
    /** How far the untrained card drifts either side of the true heading, in degrees. */
    public static final float DRIFT = 12f;
    /** How far ahead Second Nature's mark looks, in milliseconds. */
    public static final long AHEAD_MS = 5000;
    /** The dimmest a far pip reads at Near and Far, as a share of a near one. */
    public static final float FAR_DIM = 0.4f;
    /** Within this many blocks a pip reads at full brightness. */
    public static final double NEAR = 64;

    private Fidelity() {}

    // ---- Navigation -------------------------------------------------------------------------------------------------

    /** How far the card drifts either side of the true heading, in degrees: {@link #DRIFT} at level 0, none from Steady Card. */
    public static float drift(int navigation) {
        return navigation >= STEADY ? 0f : DRIFT * (STEADY - Math.max(0, navigation)) / STEADY;
    }

    /** The degrees between marks on the card: the cardinals alone, then the half-points, then every 15. */
    public static int tickEvery(int navigation) {
        return navigation >= STEADY ? 15 : navigation >= WAYMARKS ? 45 : 90;
    }

    /** Whether the places you have found show on the card. */
    public static boolean placesShown(int navigation) { return navigation >= WAYMARKS; }

    /**
     * A place's pip brightness, 0..1, by its distance and how far the card reaches: full before Near and Far, and
     * from it full within {@link #NEAR} blocks, dimming to {@link #FAR_DIM} at {@code reach}.
     */
    public static float nearness(int navigation, double distance, double reach) {
        if (navigation < NEAR_FAR || distance <= NEAR || reach <= NEAR) return 1f;
        double t = Math.min(1, (distance - NEAR) / (reach - NEAR));
        return (float) (1 - t * (1 - FAR_DIM));
    }

    /** Whether the card holds north outside the overworld, where it otherwise swings about. */
    public static boolean holdsNorth(int navigation) { return navigation >= LODESTONE; }

    // ---- Self Awareness ---------------------------------------------------------------------------------------------

    /** The steps a vital reads in: 4, 8, 16, or 0 for exactly. */
    public static int steps(int selfAwareness) {
        return selfAwareness >= EXACT ? 0 : selfAwareness >= CLOSE ? 16 : selfAwareness >= FINER ? 8 : 4;
    }

    /** A vital's true fraction as it is felt: rounded up to the level's step, so anything left reads as something. */
    public static float felt(float fraction, int selfAwareness) {
        float f = Math.max(0f, Math.min(1f, fraction));
        int n = steps(selfAwareness);
        if (n == 0 || f == 0f) return f;
        return Math.min(1f, (float) Math.ceil(f * n - 1e-4f) / n);
    }

    /** Whether each bar marks where it is heading ({@link #ahead}). */
    public static boolean foresees(int selfAwareness) { return selfAwareness >= SECOND_NATURE; }

    /**
     * Where a bar will stand {@link #AHEAD_MS} from now at {@code perMs} (its change per millisecond), clamped to the
     * bar; NaN when it is steady (under half a percent's change over that time), so no mark is drawn.
     */
    public static float ahead(float fraction, float perMs) {
        float change = perMs * AHEAD_MS;
        if (!Float.isFinite(change) || Math.abs(change) < 0.005f) return Float.NaN;
        return Math.max(0f, Math.min(1f, fraction + change));
    }
}
