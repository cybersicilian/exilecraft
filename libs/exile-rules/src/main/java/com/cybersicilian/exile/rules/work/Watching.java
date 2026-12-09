package com.cybersicilian.exile.rules.work;

/**
 * Learning a craft by watching someone better at it work a station (docs/station-work.md § Watching teaches; Ian,
 * 2026-12-03: "Observing them, depending on some skill ... can give me XP depending on THEIR skill"). Each stroke an
 * artisan works while a player watches pays the watcher XP in the craft the station trains, and a little Observation.
 * Pure rule, no Minecraft: the caller decides who is watching (near, looking, not idle) and counts the strokes.
 *
 * <ul>
 *   <li>Only a better artisan teaches: nothing until the artisan is {@link #GAP} levels above the watcher in the craft,
 *       so watching your equal or worse pays nothing, and watching alone never carries you closer than that.</li>
 *   <li>A wider gap teaches more, up to {@link #GAP_CAP} levels' worth, so a grandmaster does not flood a novice.</li>
 *   <li>Observation sharpens it: up to twice as much at level 99.</li>
 *   <li>The same artisan teaches less through the day: the n-th paying stroke of one artisan today pays
 *       {@code 1 / (1 + n / HALF_AT)}, and none past {@link #DAILY_STROKES}.</li>
 * </ul>
 */
public final class Watching {
    /** How far a watcher may stand from the work, in blocks. */
    public static final double RANGE = 8;
    /** How near the work the watcher's gaze must fall: the cosine of the widest angle off it (about 25 degrees). */
    public static final double GAZE_COS = 0.9;
    /** No input for this long and the watcher is idle, not watching (milliseconds). */
    public static final long IDLE_MS = 60_000;
    /** The artisan must be this many levels above the watcher in the craft before watching teaches anything. */
    public static final int GAP = 5;
    /** The widest gap that still teaches more. */
    public static final int GAP_CAP = 30;
    /** Craft XP a stroke pays at a gap of ten levels, before Observation and the day's falloff. */
    public static final double BASE_XP = 1.0;
    /** Observation XP a paying stroke gives, before the day's falloff. */
    public static final double OBSERVATION_XP = 1.0;
    /** Paying strokes of one artisan in a day after which each pays half. */
    public static final int HALF_AT = 20;
    /** Paying strokes of one artisan in a day after which watching them pays nothing more. */
    public static final int DAILY_STROKES = 120;

    /** What one watched stroke pays: XP in the craft, and in Observation. Both zero when it teaches nothing. */
    public record Lesson(double craftXp, double observationXp) {
        public static final Lesson NONE = new Lesson(0, 0);

        public boolean teaches() {
            return craftXp > 0;
        }
    }

    private Watching() {}

    /**
     * What a stroke pays a watcher.
     *
     * @param artisanLevel the artisan's level in the craft
     * @param watcherLevel the watcher's level in the same craft
     * @param observation  the watcher's Observation level
     * @param watchedToday paying strokes of this artisan the watcher has already seen today
     */
    public static Lesson lesson(int artisanLevel, int watcherLevel, int observation, int watchedToday) {
        int gap = clamp(artisanLevel) - clamp(watcherLevel);
        if (gap < GAP || watchedToday >= DAILY_STROKES) return Lesson.NONE;
        double falloff = 1.0 / (1.0 + Math.max(0, watchedToday) / (double) HALF_AT);
        double craft = BASE_XP * Math.min(gap, GAP_CAP) / 10.0 * sharpness(observation) * falloff;
        return new Lesson(craft, OBSERVATION_XP * falloff);
    }

    /** Observation's lift on what watching teaches: 1 at level 1, 2 at level 99. */
    public static double sharpness(int observation) {
        return 1.0 + (clamp(observation) - 1) / (double) (StationPace.MAX_LEVEL - 1);
    }

    /** Whether a gaze along {@code (lx, ly, lz)} (a unit vector) from the eye falls on a point {@code (dx, dy, dz)} away. */
    public static boolean looksAt(double lx, double ly, double lz, double dx, double dy, double dz) {
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-6) return true;
        if (d > RANGE) return false;
        return (lx * dx + ly * dy + lz * dz) / d >= GAZE_COS;
    }

    private static int clamp(int level) {
        return Math.max(1, Math.min(StationPace.MAX_LEVEL, level));
    }
}
