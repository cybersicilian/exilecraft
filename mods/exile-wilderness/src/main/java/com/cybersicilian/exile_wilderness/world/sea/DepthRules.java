package com.cybersicilian.exile_wilderness.world.sea;

/**
 * How the sea darkens as you go down (docs/oceans.md, "Wave 3: the deep"), pure so the unit tests hold it without the
 * game. Vanilla's water fog keeps the biome's bright colour all the way to the bottom; here it fails from
 * {@link #TWILIGHT} blocks under the waves to {@link #MIDNIGHT}, where the water is near black and you see
 * {@link #IN_THE_DARK} blocks. The sight of a diver with night vision or conduit power fails half as much. The same
 * rule holds in the Fathom, whose water is the overworld's carried on down.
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

    /** The nearest the dark ever closes in, in blocks. */
    public static final float NEAREST = 8f;
    /** Blocks the fog's end keeps short of where a world stops. */
    static final float SPARE = 2f;

    /**
     * Where the fog ends for an eye at this height: by the dark, and short of where this world's sea stops (the
     * overworld's rock and lava at {@link Fathom#OVERWORLD_END}, the Fathom's top), so neither edge is ever in sight,
     * aided eyes included.
     */
    public static float fog(boolean fathom, double eye, float far, float dark) {
        float end = fogEnd(far, dark);
        if (fathom || eye < 0) {
            float edge = (float) (fathom ? Fathom.TOP - eye : eye - Fathom.OVERWORLD_END) - SPARE;
            end = Math.min(end, Math.max(NEAREST, edge));
        }
        return end;
    }

    /** Where the fog ends: {@code far} in sunlit water, closing by equal ratios to {@link #IN_THE_DARK}; never farther. */
    public static float fogEnd(float far, float dark) {
        return far <= IN_THE_DARK ? far : (float) (far * Math.pow(IN_THE_DARK / far, dark));
    }
}
