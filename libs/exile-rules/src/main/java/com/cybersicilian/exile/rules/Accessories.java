package com.cybersicilian.exile.rules;

/**
 * Accessory slots (design call 4 in docs/progression/DESIGN-CALLS.md): one generic pool beside the back slot, which
 * holds the one worn pack. The pool starts at {@link #POOL_START} and grows to {@link #POOL_MAX}; the inventory shows
 * every slot the pool can grow to, the ones not open yet blocked out.
 */
public final class Accessories {
    /** Pool slots every player starts with. */
    public static final int POOL_START = 3;
    /** Pool slots at most. */
    public static final int POOL_MAX = 6;

    private Accessories() {}

    /** Pool slots shown: every one the pool can grow to, or more when another source has added some. */
    public static int poolShown(int open) {
        return Math.max(POOL_MAX, open);
    }
}
