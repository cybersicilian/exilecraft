package com.cybersicilian.exile_core.music;

/**
 * The music director's layers, top first: the highest layer with a track plays ({@code docs/score-and-scenes.md}
 * "The music director"). Each layer says how its music comes and goes, in ticks: {@code fadeIn} for its own track,
 * {@code cutIn} for whatever lower track it takes over from, {@code fadeOut} when it ends with nothing above, and
 * whether ending it leaves the breath (a spell of no ground music) behind.
 */
public enum MusicLayer {
    /** A story scene; scenes play their own cue ({@code SceneClient}), so the director only gets out of the way. */
    SCENE(0, 20, 20, true),
    /** A boss fight: its intro starts at once and whatever was playing fades in a second. */
    BOSS(0, 20, 40, true),
    /** Raids, challenge nights. */
    EVENT(70, 70, 80, true),
    /** Towns, structures, homes and special areas, such as each level of the Sunken Foundry. */
    PLACE(70, 70, 80, true),
    /** Biome, ring and dimension; vanilla's music stands in until the pack's ground tracks exist. */
    GROUND(40, 40, 80, false),
    /** The ambient beds between ground pieces. */
    BED(160, 160, 160, false);

    public final int fadeIn;
    public final int cutIn;
    public final int fadeOut;
    public final boolean breath;

    MusicLayer(int fadeIn, int cutIn, int fadeOut, boolean breath) {
        this.fadeIn = fadeIn;
        this.cutIn = cutIn;
        this.fadeOut = fadeOut;
        this.breath = breath;
    }

    /** Whether this layer plays over {@code other}. */
    public boolean above(MusicLayer other) {
        return ordinal() < other.ordinal();
    }
}
