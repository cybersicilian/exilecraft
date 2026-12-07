package com.cybersicilian.exile.rules;

/**
 * How a creature's level reads against yours (docs/progression/balance.md § 6): by act band ({@link Scaling#ACT_BANDS}),
 * not raw levels, so "a band above" means the next act's foes. Grey below your band, white on it, yellow one band
 * above, red two or more: the soft gate made visible on the look-at card and the bestiary.
 */
public final class LevelGap {
    /** The four reads, with how many skull pips each shows. */
    public enum Read {
        BELOW(1), ON(1), ABOVE(2), DANGER(3);

        public final int pips;

        Read(int pips) {
            this.pips = pips;
        }
    }

    private LevelGap() {}

    /** The creature's level read against the looker's weapon skill (1 to 99), placed on the level scale. */
    public static Read readForSkill(int creatureLevel, int skill) {
        return read(creatureLevel, Scaling.levelOfSkill(skill));
    }

    /** The act band a level falls in: the first band whose top reaches it (bands share their edges). */
    public static int band(int level) {
        int[][] bands = Scaling.ACT_BANDS;
        for (int i = 0; i < bands.length; i++) if (level <= bands[i][1]) return i;
        return bands.length - 1;
    }

    /** The creature's level read against the looker's, both on the 1 to 999 scale. */
    public static Read read(int creatureLevel, int yourLevel) {
        int gap = band(creatureLevel) - band(yourLevel);
        if (gap < 0) return Read.BELOW;
        if (gap == 0) return Read.ON;
        return gap == 1 ? Read.ABOVE : Read.DANGER;
    }
}
