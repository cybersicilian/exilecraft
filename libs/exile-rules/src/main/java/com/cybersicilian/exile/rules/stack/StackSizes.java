package com.cybersicilian.exile.rules.stack;

/** Shared stack policy: enlarge stackable defaults without making equipment stackable. */
public final class StackSizes {
    public static final int MULTIPLIER = 4;
    public static final int MAX = 256;

    private StackSizes() {}

    /** Applies true x4, with overflow reported rather than silently wrapping. */
    public static int defaultSize(int original) {
        return original > 1 ? Math.multiplyExact(original, MULTIPLIER) : original;
    }
}
