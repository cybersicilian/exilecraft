package com.cybersicilian.exile_core.client.perf;

/** Direct-mapped, bounded cache for repeated decimal spellings during one vertex-array read. */
public final class ExactFloats {
    private final String[] spellings = new String[256];
    private final float[] values = new float[spellings.length];

    public float parse(String text) {
        int h = text.hashCode();
        int slot = (h ^ (h >>> 16)) & (spellings.length - 1);
        if (text.equals(spellings[slot])) return values[slot];
        float value = decimal(text);
        spellings[slot] = text;
        values[slot] = value;
        return value;
    }

    // Up to 2^24 both integer operands are exact binary32 values. Java division then rounds
    // once, including midpoint ties. Preserve the sign of zero and defer every other syntax.
    private static float decimal(String text) {
        int length = text.length();
        if (length == 0 || length > 10) return Float.parseFloat(text);
        boolean minus = text.charAt(0) == '-';
        int start = minus ? 1 : 0;
        int digits = 0, scale = 1;
        boolean fraction = false;
        for (int i = start; i < length; i++) {
            char c = text.charAt(i);
            if (c == '.' && !fraction && i > start && i + 1 < length) {
                fraction = true;
                continue;
            }
            int digit = c - '0';
            if (digit < 0 || digit > 9) return Float.parseFloat(text);
            digits = digits * 10 + digit;
            if (fraction) scale *= 10;
            if (digits > (1 << 24) || scale > (1 << 24)) return Float.parseFloat(text);
        }
        if (start == length) return Float.parseFloat(text);
        float value = (float)digits / scale;
        return minus ? -value : value;
    }
}
