package com.cybersicilian.exile_core.multiblock.form;

import java.util.Arrays;

/** Equally spaced keys in hundredths of a turn or of the mechanism's travel. */
public final class StrokeTrack {
    public static final StrokeTrack NONE = new StrokeTrack(new int[0]);
    private final int[] keys;

    private StrokeTrack(int[] keys) { this.keys = keys; }

    public static StrokeTrack of(int[] keys) {
        if (keys.length == 0) return NONE;
        if (keys.length < 2 || keys.length > 32 || keys[0] != 0 || keys[keys.length - 1] % 100 != 0)
            throw new IllegalArgumentException("Stroke must start at rest and end on a whole turn");
        for (int key : keys) if (key < -800 || key > 800) throw new IllegalArgumentException("Stroke out of range");
        return new StrokeTrack(keys.clone());
    }

    public int[] keys() { return keys.clone(); }

    /** Cubic Hermite, zero velocity at a stop or reversal. A harmonic mean keeps each interval monotone. */
    private float tangent(int i) {
        if (i == 0 || i == keys.length - 1) return 0;
        float a = keys[i] - keys[i - 1], b = keys[i + 1] - keys[i];
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    public float sample(float fraction) {
        if (keys.length == 0) return 0;
        float at = Math.clamp(fraction, 0f, 1f) * (keys.length - 1);
        int i = Math.min((int) at, keys.length - 2);
        float t = at - i, back = 1 - t;
        return (keys[i] + (keys[i + 1] - keys[i]) * t * t * (3 - 2 * t)
                + back * t * (back * tangent(i) - t * tangent(i + 1))) / 100f;
    }

    @Override public boolean equals(Object o) { return o instanceof StrokeTrack track && Arrays.equals(keys, track.keys); }
    @Override public int hashCode() { return Arrays.hashCode(keys); }
}
