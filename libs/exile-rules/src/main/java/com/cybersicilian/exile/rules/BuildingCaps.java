package com.cybersicilian.exile.rules;

/**
 * How much one Effortless Building placement may do in survival, by Construction level (#2186): the block swap, the
 * rulers (build modes), mirror and array are open from the start, but their size is earned by building, as FTB
 * Ultimine's cap is by Mining ({@link UltimineRange}). At Construction 0 a placement lays a three-block line. Core caps
 * Effortless Building's own config to these; the config's own figures still bound them from above, and creative play
 * is never capped.
 *
 * @param blocks      blocks one placement lays, all modifiers together
 * @param perAxis     blocks along any one axis of a build mode (the ruler's length)
 * @param reach       how far a build mode reaches, in blocks
 * @param mirror      a mirror's radius, in blocks
 * @param arrayCount  copies an array makes
 * @param arrayOffset how far apart an array's copies may stand, in blocks
 */
public record BuildingCaps(int blocks, int perAxis, int reach, int mirror, int arrayCount, int arrayOffset) {
    /** Construction level, then its caps, rising; the last step reached holds. */
    private static final int[] LEVELS = {0, 10, 25, 40, 55, 70, 85, 99};
    private static final BuildingCaps[] STEPS = {
            new BuildingCaps(3, 3, 6, 3, 1, 3),
            new BuildingCaps(9, 5, 8, 5, 2, 5),
            new BuildingCaps(27, 8, 10, 8, 3, 8),
            new BuildingCaps(64, 12, 14, 12, 4, 12),
            new BuildingCaps(128, 16, 18, 16, 6, 16),
            new BuildingCaps(256, 24, 24, 24, 8, 24),
            new BuildingCaps(512, 32, 28, 32, 12, 32),
            new BuildingCaps(1024, 48, 32, 48, 16, 48)};

    /** The caps at this Construction level. */
    public static BuildingCaps at(int constructionLevel) {
        BuildingCaps caps = STEPS[0];
        for (int i = 0; i < LEVELS.length; i++) if (constructionLevel >= LEVELS[i]) caps = STEPS[i];
        return caps;
    }
}
