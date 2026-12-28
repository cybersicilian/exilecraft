package com.cybersicilian.exile.rules.world;

/**
 * The deep mine's bad air (#321): firedamp (methane) and blackdamp (carbon dioxide) held as pockets in the workings,
 * and the props that hold a wide roof up. A pocket changes only when a block is mined or a flame is set beside it,
 * and between samples it thins by its half-life, worked out at read time, so nothing ticks. The canary, the Davy lamp,
 * the blast and the cave-in all read the same numbers. Plain data in, plain data out.
 */
public final class MineAir {
    private MineAir() {}

    /**
     * The tunables, read from {@code exile/deep_mine/*.json}.
     *
     * @param depthLine          below this y, any unventilated working gathers a little of both damps
     * @param seamMethane        firedamp a mined seam block (coal, sulphur) lets out in an unventilated working
     * @param deepMethane        firedamp any mined block below the depth line lets out
     * @param deepBlackdamp      blackdamp any mined block below the depth line lets out
     * @param halfLifeSeconds    how fast a pocket thins on its own
     * @param explodeAt          firedamp at which a naked flame sets it off
     * @param canaryQuietAt      bad air (both damps) at which the canary stops singing
     * @param lampBlueAt         firedamp at which the Davy lamp's flame burns tall and blue
     * @param lampLowAt          blackdamp at which the Davy lamp's flame sinks low
     * @param ventReach          air blocks walked from the face looking for the sky or a turning fan
     * @param caveSpan           the narrower width of an open roof at which it may fall
     * @param caveChance         the chance a mined block brings a roof one block over the span down
     * @param caveChanceMax      the most that chance grows to
     * @param propReach          how far a prop holds the roof up, in blocks across
     */
    public record Rules(int depthLine, double seamMethane, double deepMethane, double deepBlackdamp,
            double halfLifeSeconds, double explodeAt, double canaryQuietAt, double lampBlueAt, double lampLowAt,
            int ventReach, int caveSpan, double caveChance, double caveChanceMax, int propReach) {
        public static final Rules DEFAULT = new Rules(0, 3, 0.125, 0.25, 600, 8, 3, 3, 3, 96, 5, 0.04, 0.3, 3);
    }

    /** A working's air: firedamp and blackdamp, in the same units as the thresholds. */
    public record Pocket(double methane, double blackdamp) {
        public static final Pocket EMPTY = new Pocket(0, 0);

        public Pocket {
            methane = Math.max(0, methane);
            blackdamp = Math.max(0, blackdamp);
        }

        /** Both damps together: what a canary feels. */
        public double bad() { return methane + blackdamp; }

        public boolean empty() { return methane < 1e-3 && blackdamp < 1e-3; }
    }

    /** What a mined block was. */
    public enum Face { SEAM, ROCK }

    /** The caged canary: it sings in good air and falls quiet in bad. */
    public enum Canary { SINGS, QUIET }

    /** The Davy lamp's flame. Its ordinal is the lamp's model state. */
    public enum Flame { STEADY, BLUE, LOW }

    /** A pocket after {@code seconds} on its own. */
    public static Pocket thin(Pocket p, double seconds, Rules r) {
        if (seconds <= 0 || r.halfLifeSeconds() <= 0) return p;
        double k = Math.pow(0.5, seconds / r.halfLifeSeconds());
        return new Pocket(p.methane() * k, p.blackdamp() * k);
    }

    /**
     * The pocket after a block is mined at {@code y}. A ventilated working (moving air reaches the face) is swept
     * clean; an unventilated one gathers firedamp from seams anywhere and both damps below the depth line.
     */
    public static Pocket mined(Pocket p, Face face, int y, boolean ventilated, Rules r) {
        if (ventilated) return Pocket.EMPTY;
        boolean deep = y < r.depthLine();
        double m = (face == Face.SEAM ? r.seamMethane() : 0) + (deep ? r.deepMethane() : 0);
        double b = deep ? r.deepBlackdamp() : 0;
        return new Pocket(p.methane() + m, p.blackdamp() + b);
    }

    /** True when a naked flame in this pocket sets it off. */
    public static boolean explodes(Pocket p, Rules r) {
        return r.explodeAt() > 0 && p.methane() >= r.explodeAt();
    }

    /** The blast's strength: 2 at the threshold, growing with the gas to TNT's 4. */
    public static float blast(Pocket p, Rules r) {
        if (!explodes(p, r)) return 0;
        return (float) Math.min(4.0, 1.0 + p.methane() / r.explodeAt());
    }

    public static Canary canary(Pocket p, Rules r) {
        return p.bad() >= r.canaryQuietAt() ? Canary.QUIET : Canary.SINGS;
    }

    /** Firedamp first: a tall blue flame is the warning that matters most. */
    public static Flame lamp(Pocket p, Rules r) {
        if (p.methane() >= r.lampBlueAt()) return Flame.BLUE;
        if (p.blackdamp() >= r.lampLowAt()) return Flame.LOW;
        return Flame.STEADY;
    }

    /** An open roof's span: the narrower of its two runs, so a long narrow drift stands and a wide room may not. */
    public static int span(int runX, int runZ) {
        return Math.max(0, Math.min(runX, runZ));
    }

    /** The chance one mined block brings an unpropped roof of {@code span} down: none below the line, then rising. */
    public static double caveIn(int span, boolean propped, Rules r) {
        if (propped || span < r.caveSpan()) return 0;
        return Math.min(r.caveChanceMax(), r.caveChance() * (span - r.caveSpan() + 1));
    }
}
