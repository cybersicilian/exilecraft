package com.cybersicilian.exile.rules.crime;

/**
 * The watch's rules (docs/crime/watch.md): what a guard does about a player's {@link Heat.Band}, what each way out of a
 * stop costs, and how a sentence runs. Pure: the guards, the cell and the talk box are Exile Commons' {@code law/watch}.
 * Times are in ticks unless named in seconds.
 */
public final class WatchRules {
    /** What a guard does on seeing a player. */
    public enum Response { NONE, SHADOW, CHALLENGE, ATTACK }

    /** Blocks a guard watches across. */
    public static final double SIGHT = 24;
    /** A suspect is shadowed this long, from about this far, and not by the same guard again for the cooldown. */
    public static final int SHADOW_TICKS = 600, SHADOW_COOLDOWN_TICKS = 3600;
    public static final double SHADOW_DISTANCE = 7;
    /** A guard stops a wanted player this close, and gives up walking to them after this long. */
    public static final double STOP_DISTANCE = 3;
    public static final int APPROACH_TICKS = 400;
    /** A stop ends as walking away once the player is this far from the guard. */
    public static final double WALK_OFF = 10;
    /** Between a guard's shout and the first blow: an outlaw's, or after walking away from a stop. */
    public static final int SHOUT_TICKS = 40;
    /** Guards hunt someone who resisted or was shouted at this long after a guard last saw them. */
    public static final int HUNT_TICKS = 3600;
    /** Heat for walking away from a stop after the warning. */
    public static final int RESIST_HEAT = 2;
    /** A town's watch leaves someone be this long after a threat or a lie works (one day). */
    public static final int STAND_DOWN_TICKS = 24000;
    /** The watch knows where an escaped prisoner is, seen or not, this long. */
    public static final int CALLED_TICKS = 1200;
    /** The shortest sentence, in real seconds. */
    public static final int MIN_SENTENCE_SECONDS = 20;
    /** Breaking out adds at least this much heat. */
    public static final int ESCAPE_MIN_HEAT = 3;
    /** Real seconds in an in-game hour (1000 ticks): Doing Time trains per hour served. */
    public static final int SECONDS_PER_HOUR = 50;
    /** Bribes to one guard that put them on the payroll, and the days it lasts (Bribery's On the Payroll). */
    public static final int PAYROLL_BRIBES = 3, PAYROLL_DAYS = 7;
    /** A guard's bribe, Grease and handing back the goods, each as a share of the fine. */
    public static final double BRIBE_SHARE = 0.6, GREASE_SHARE = 0.5, GOODS_SHARE = 0.5;
    /** How sure a guard is that it was you, against a lie: the witnesses' certainty stays with the law, so the middle. */
    public static final double GUARD_CERTAINTY = 0.5;
    /** Doing Time's unlocks: Model Prisoner (a third off) and Tunnel (one wall block a night). */
    public static final int MODEL_PRISONER = 20, TUNNEL = 70;
    /** Bribery's unlocks: Grease (half the fine, sure) and On the Payroll. */
    public static final int GREASE = 45, PAYROLL = 70;

    private WatchRules() {}

    /**
     * What a guard does about a player.
     *
     * @param band        the player's band with the guard's town
     * @param hunted      the player resisted, or an outlaw was shouted at: guards fight on sight
     * @param lookingAway the town's watch stood down, or this guard is on the player's payroll
     */
    public static Response response(Heat.Band band, boolean hunted, boolean lookingAway) {
        if (lookingAway) return Response.NONE;
        if (hunted) return Response.ATTACK;
        return switch (band) {
            case CLEAN -> Response.NONE;
            case SUSPECT -> Response.SHADOW;
            case WANTED -> Response.CHALLENGE;
            case OUTLAW -> Response.ATTACK;
        };
    }

    /**
     * Real seconds to serve: the charter's sentence, less Doing Time's {@code doing_time.sentence_length} bonus, and a
     * third off for a Model Prisoner; never under {@link #MIN_SENTENCE_SECONDS}.
     */
    public static int sentenceSeconds(int charterSeconds, double lessSentence, boolean modelPrisoner) {
        double s = Math.max(0, charterSeconds) * (1 - clamp01(lessSentence));
        if (modelPrisoner) s *= 2.0 / 3.0;
        return Math.max(MIN_SENTENCE_SECONDS, (int) Math.round(s));
    }

    /** Heat for leaving a cell early: half the heat being served, at least {@link #ESCAPE_MIN_HEAT}. */
    public static int escapeHeat(int heat) {
        return Math.max(ESCAPE_MIN_HEAT, (Math.max(0, heat) + 1) / 2);
    }

    /** What handing back the goods costs on top of them. */
    public static long goodsFine(long fine) {
        return share(fine, GOODS_SHARE);
    }

    /** What Grease costs: half the fine, into the guard's pocket. */
    public static long greaseFine(long fine) {
        return share(fine, GREASE_SHARE);
    }

    /** What a guard's bribe starts from, before Bribery's discount ({@link Persuasion#bribeCost}). */
    public static long bribeBase(long fine) {
        return Math.max(1, share(fine, BRIBE_SHARE));
    }

    /**
     * How grave the heat is, 1 to 5, for {@link Persuasion#chance} and {@link Persuasion#failHeat}: a guard knows the
     * heat, not the crime, so hotter heat stands for a graver one.
     */
    public static int severity(int heat) {
        return Math.max(1, Math.min(5, 1 + Math.max(0, heat) / 5));
    }

    /** Whether a guard bribed {@code bribes} times, last on {@code lastBribeDay}, still looks away on {@code today}. */
    public static boolean onPayroll(int bribes, long lastBribeDay, long today) {
        return bribes >= PAYROLL_BRIBES && today >= lastBribeDay && today - lastBribeDay < PAYROLL_DAYS;
    }

    /** Whole in-game hours in {@code seconds} served. */
    public static int hoursServed(int seconds) {
        return Math.max(0, seconds) / SECONDS_PER_HOUR;
    }

    /** Seconds left of a {@code sentence} with {@code servedTicks} served. */
    public static int secondsLeft(int sentence, long servedTicks) {
        return (int) Math.max(0, sentence - Math.max(0, servedTicks) / 20);
    }

    /** The share of a sentence served, 0 to 1. */
    public static double servedShare(int sentence, long servedTicks) {
        return sentence <= 0 ? 1 : clamp01(Math.max(0, servedTicks) / 20.0 / sentence);
    }

    public static boolean served(int sentence, long servedTicks) {
        return secondsLeft(sentence, servedTicks) == 0;
    }

    private static long share(long fine, double share) {
        return Math.round(Math.max(0, fine) * share);
    }

    private static double clamp01(double v) {
        return Double.isNaN(v) ? 0 : Math.max(0, Math.min(1, v));
    }
}
