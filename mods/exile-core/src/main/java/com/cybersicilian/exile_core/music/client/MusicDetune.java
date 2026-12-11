package com.cybersicilian.exile_core.music.client;

import java.util.function.DoubleSupplier;

/**
 * Where the director's music is pitched (#2379: near an open rift the world's music detunes, a playback effect, not
 * new tracks). Another mod sets {@link #source} on the client to the pitch it wants now (1 is true pitch); each
 * playing track eases toward it ({@link FadingMusic#tick}). Vanilla's own music, which isn't tickable, keeps its pitch.
 */
public final class MusicDetune {
    /** How far a track moves toward the wanted pitch each tick. */
    static final float EASE = 0.05f;
    /** The pitch wanted now; set by the client's startup, never on a server. */
    public static volatile DoubleSupplier source = () -> 1.0;

    private MusicDetune() {}

    /** The wanted pitch, kept within half and double. */
    static float target() {
        double p = source.getAsDouble();
        return (float) Math.max(0.5, Math.min(2.0, Double.isFinite(p) ? p : 1.0));
    }
}
