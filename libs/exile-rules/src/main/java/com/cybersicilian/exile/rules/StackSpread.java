package com.cybersicilian.exile.rules;

import java.util.function.IntUnaryOperator;

/**
 * Lay equal shares of one stack in selected slots. Bit i means slot i in the caller's inventory.
 * A nearly full slot takes only what fits. Keep all spare items in hand for the next pattern.
 */
public record StackSpread(long slots, int each, int used) {
    public static final StackSpread NONE = new StackSpread(0, 0, 0);
    public static final int EVEN = 0;

    /** Refuse an invalid or stale selection as a unit, without silently moving its share elsewhere. */
    public static StackSpread plan(int size, long slots, int held, int limit, IntUnaryOperator room) {
        int count = Long.bitCount(slots);
        if (size < 1 || size > Long.SIZE || count == 0 || (size < Long.SIZE && (slots >>> size) != 0)
                || held < count || limit < 0) return NONE;
        int each = limit == EVEN ? held / count : Math.min(limit, held / count);
        int used = 0;
        for (long bits = slots; bits != 0; bits &= bits - 1) {
            int capacity = room.applyAsInt(Long.numberOfTrailingZeros(bits));
            if (capacity <= 0) return NONE;
            used += Math.min(each, capacity);
        }
        return new StackSpread(slots, each, used);
    }

    public int amount(int slot, int room) {
        return slot >= 0 && slot < Long.SIZE && (slots & (1L << slot)) != 0 ? Math.max(0, Math.min(each, room)) : 0;
    }
}
