package com.cybersicilian.exile_core.client.perf;

/** Direct-mapped, bounded cache for repeated decimal spellings during one vertex-array read. */
public final class ExactFloats {
    private final String[] spellings = new String[256];
    private final float[] values = new float[spellings.length];

    public float parse(String text) {
        int h = text.hashCode();
        int slot = (h ^ (h >>> 16)) & (spellings.length - 1);
        if (text.equals(spellings[slot])) return values[slot];
        float value = Float.parseFloat(text);
        spellings[slot] = text;
        values[slot] = value;
        return value;
    }
}
