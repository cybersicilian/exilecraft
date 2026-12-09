package com.cybersicilian.exile.rules.chemistry;

/**
 * Hydroactive metals (#2768, docs/plans/hbm-port.md keep row 14): the alkali metals burn or burst when wet. Each metal
 * has a {@code vigour}, its place down the alkali column (lithium 1, sodium 2, potassium 3, rubidium 4, caesium 5): the
 * higher it is, the sooner water sets it off and the harder it goes.
 *
 * <ul>
 *   <li><b>Dropped.</b> A wet item reacts by chance each second ({@link #chancePerSecond}); in water a metal from sodium
 *   down goes at once, rain takes longer. The whole stack goes: it burns (lithium only burns) and from sodium down it
 *   bursts, harder with the stack ({@link #dropped}).</li>
 *   <li><b>Carried.</b> A pocket is wet only in water, never in rain. Each second in water the carrier is burnt by
 *   every hydroactive stack ({@link #carriedHarm}) and part of it is spent ({@link #carriedLoss}).</li>
 *   <li><b>Dry</b> metal is safe, however much of it.</li>
 * </ul>
 * Pure: which items are hydroactive, and their vigour, are the caller's data.
 */
public final class Hydroactive {
    private Hydroactive() {}

    /** How wet a thing is: dry, rained on (open sky in rain), or in water. */
    public enum Wet { DRY, RAIN, WATER }

    public static final int MAX_VIGOUR = 5;
    /** The largest burst, TNT's power: a full stack of potassium, not a crater. */
    public static final float MAX_BLAST = 4f;
    /** The most a carrier is burnt in one second, from all stacks together. */
    public static final float MAX_HARM = 6f;

    /**
     * What a dropped stack does when it goes.
     *
     * @param blast  explosion power (0: it only burns)
     * @param fire   whether it burns (hydrogen catches)
     * @param ignite how far around it things catch fire, in blocks
     */
    public record Reaction(float blast, boolean fire, double ignite) {
        public static final Reaction NONE = new Reaction(0, false, 0);

        public boolean happens() { return fire || blast > 0; }
    }

    static int check(int vigour) {
        if (vigour < 1 || vigour > MAX_VIGOUR) throw new IllegalArgumentException("vigour 1 to " + MAX_VIGOUR + ", got " + vigour);
        return vigour;
    }

    /** The chance a wet item reacts in one second: in water half per vigour (sodium down: certain), in rain v²/20. */
    public static double chancePerSecond(int vigour, Wet wet) {
        int v = check(vigour);
        return switch (wet) {
            case DRY -> 0;
            case WATER -> Math.min(1, 0.5 * v);
            case RAIN -> Math.min(1, 0.05 * v * v);
        };
    }

    /**
     * A dropped stack of {@code count} going off: it burns, and from sodium down it bursts with a blast that grows with
     * the square root of the stack (sodium: 0.5 for one, 2 for 16, 4 for 64) to {@link #MAX_BLAST}.
     */
    public static Reaction dropped(int vigour, int count) {
        int v = check(vigour);
        if (count <= 0) return Reaction.NONE;
        float blast = v <= 1 ? 0 : (float) Math.min(MAX_BLAST, 0.5 * (v - 1) * Math.sqrt(count));
        return new Reaction(blast, true, 1 + 0.5 * v);
    }

    /** What one stack of {@code count} burns its carrier for in one second: only in water; 0.5·v·√count, to the cap. */
    public static float carriedHarm(int vigour, int count, Wet wet) {
        int v = check(vigour);
        if (wet != Wet.WATER || count <= 0) return 0;
        return (float) Math.min(MAX_HARM, 0.5 * v * Math.sqrt(count));
    }

    /** How many of a carried stack of {@code count} are spent in one second in water: a quarter, at least one. */
    public static int carriedLoss(int count, Wet wet) {
        if (wet != Wet.WATER || count <= 0) return 0;
        return Math.min(count, Math.max(1, (count + 3) / 4));
    }
}
