package com.cybersicilian.exile.rules.work;

/**
 * A lumber mill's cutting plan (#2332, docs/progression/processing-ladders.md, wood): how the plank-worth of one log is
 * shared among the products it is cut into in one pass. The share is in planks: a log worth six planks on the plan
 * {@link #MIXED} gives four as planks, one as slabs and one as sticks. Each product's count per plank comes from the
 * pack's own recipe for it (two slabs a plank, two sticks a plank in vanilla), so the plan only decides the share.
 * <p>
 * The factory's own steps (#2682): the debarker takes {@link #BARK_PER_LOG} bark off each log before the saw (none off
 * a log already stripped), and the grader sends a share that can't make a whole piece ({@link #grade}) down to parts:
 * a beam takes {@link #BEAM_PLANKS} planks' worth, and the short end left over is an offcut, cut into sticks.
 * Pure rule, no Minecraft.
 */
public enum CutPlan {
    /** Everything as planks. */
    BOARDS(1, 0, 0, 0),
    /** Everything as slabs: decking, shelves, roofs. */
    SLABS(0, 1, 0, 0),
    /** Everything as sticks: tool handles, rails, fences. */
    STICKS(0, 0, 1, 0),
    /** Half planks, a quarter slabs, a quarter sticks; what's left over stays planks. */
    MIXED(2, 1, 1, 0),
    /** Everything as squared beams for timber framing; an odd plank is an offcut, cut into sticks. */
    BEAMS(0, 0, 0, 1);

    /** What a share is cut into. */
    public enum Product { PLANKS, SLABS, STICKS, BEAMS }

    /** Planks' worth in one squared beam. */
    public static final int BEAM_PLANKS = 2;
    /** Bark strips the debarker takes off one log with its bark on. */
    public static final int BARK_PER_LOG = 1;

    /** A share graded: {@code whole} pieces, and {@code offcuts} planks' worth too short for one, sent to parts. */
    public record Grade(int whole, int offcuts) {}

    private final int[] weights;

    CutPlan(int planks, int slabs, int sticks, int beams) {
        this.weights = new int[] {planks, slabs, sticks, beams};
    }

    /** The plan for a panel option, wrapping round. */
    public static CutPlan of(int option) {
        return values()[Math.floorMod(option, values().length)];
    }

    /**
     * Shares {@code planks} plank-worth among the products, indexed by {@link Product#ordinal()}: each its weight's part,
     * rounded down, and the remainder to the first product the plan cuts at all (planks, if it cuts planks).
     */
    public int[] split(int planks) {
        int[] out = new int[weights.length];
        if (planks <= 0) return out;
        int sum = 0;
        for (int w : weights) sum += w;
        int given = 0;
        for (int i = 0; i < weights.length; i++) {
            out[i] = planks * weights[i] / sum;
            given += out[i];
        }
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] > 0) {
                out[i] += planks - given;
                break;
            }
        }
        return out;
    }

    /** Grades {@code share} planks' worth into whole pieces of {@code perPiece} planks each and the offcuts left over. */
    public static Grade grade(int share, int perPiece) {
        if (share <= 0) return new Grade(0, 0);
        if (perPiece <= 1) return new Grade(share, 0);
        return new Grade(share / perPiece, share % perPiece);
    }

    /** Bark off one log: {@link #BARK_PER_LOG}, or none when it was stripped before it reached the deck. */
    public static int bark(boolean stripped) {
        return stripped ? 0 : BARK_PER_LOG;
    }

    /** Whether the plan cuts {@code p} at all. */
    public boolean cuts(Product p) {
        return weights[p.ordinal()] > 0;
    }
}
