package com.cybersicilian.exile_wilderness.world.sea;

/**
 * How the sea darkens as you go down (docs/oceans.md, "Wave 3: the deep"), pure so the unit tests hold it without the
 * game. Vanilla's water fog keeps the biome's bright colour all the way to the bottom; here it fails from
 * {@link #TWILIGHT} blocks under the waves to {@link #MIDNIGHT}, where the water is near black and you see
 * {@link #IN_THE_DARK} blocks. The sight of a diver with night vision or conduit power fails half as much.
 */
public final class DepthRules {
    /** Blocks under the sea's top where the light starts to fail. */
    public static final int TWILIGHT = 16;
    /** Blocks under the sea's top where it is gone. */
    public static final int MIDNIGHT = 72;
    /** How far you see in midnight water, in blocks: where the fog ends there. */
    public static final float IN_THE_DARK = 26f;
    /** The share of the water's own colour left in midnight water. */
    public static final float EMBER = 0.06f;

    private DepthRules() {
    }

    /** How dark the water is this many blocks under the sea's top: 0 in the sunlit water, 1 at midnight, eased. */
    public static float dark(double depth, boolean aided) {
        double t = Math.clamp((depth - TWILIGHT) / (MIDNIGHT - TWILIGHT), 0.0, 1.0);
        float d = (float) (t * t * (3 - 2 * t));
        return aided ? d * 0.5f : d;
    }

    /** What is left of the water's colour at this darkness: all of it at 0, {@link #EMBER} of it at 1. */
    public static float colour(float dark) {
        return 1f - (1f - EMBER) * dark;
    }

    /** Where the fog ends: {@code far} in sunlit water, closing by equal ratios to {@link #IN_THE_DARK}; never farther. */
    public static float fogEnd(float far, float dark) {
        return far <= IN_THE_DARK ? far : (float) (far * Math.pow(IN_THE_DARK / far, dark));
    }
}
