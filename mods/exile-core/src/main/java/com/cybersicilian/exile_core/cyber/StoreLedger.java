package com.cybersicilian.exile_core.cyber;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * What one Cyberspace store holds (#2375): kinds of thing and how many of each, kept in the order they came. The
 * store is a floor of cells in its owner's Cyberspace; a kind takes one cell, and stands in it as tiny blocks, one
 * tiny block a stack. So the limits are the floor's: {@link #KINDS} cells, and {@link #BLOCKS} tiny blocks a cell
 * (four by four by four). Pure arithmetic, so it is tested without the game or AE2; the key is whatever the network
 * stores ({@code AEKey} in play).
 */
public final class StoreLedger<K> {
    /** Cells on the floor: the kinds one store holds, as many as a 64k cell's. */
    public static final int KINDS = 63;
    /** Tiny blocks that fit one cell: 4 x 4 x 4 at a quarter of a block. */
    public static final int BLOCKS = 64;

    private final LinkedHashMap<K, Long> held = new LinkedHashMap<>();
    private final ToIntFunction<K> stack;

    /** {@code stack} says how many of a kind make one stack (one tiny block). */
    public StoreLedger(ToIntFunction<K> stack) {
        this.stack = stack;
    }

    private long room(K kind) {
        return (long) BLOCKS * Math.max(1, stack.applyAsInt(kind));
    }

    /** How many of {@code amount} the store takes; with {@code simulate}, nothing changes. */
    public long insert(K kind, long amount, boolean simulate) {
        if (amount <= 0) return 0;
        Long has = held.get(kind);
        if (has == null && held.size() >= KINDS) return 0;
        long takes = Math.min(amount, room(kind) - (has == null ? 0 : has));
        if (takes <= 0) return 0;
        if (!simulate) held.put(kind, (has == null ? 0 : has) + takes);
        return takes;
    }

    /** How many of {@code amount} the store gives; with {@code simulate}, nothing changes. A kind at nothing leaves its cell. */
    public long extract(K kind, long amount, boolean simulate) {
        Long has = held.get(kind);
        if (has == null || amount <= 0) return 0;
        long gives = Math.min(amount, has);
        if (!simulate) {
            if (gives == has) held.remove(kind);
            else held.put(kind, has - gives);
        }
        return gives;
    }

    /** Puts a kind back as it was saved, past any limit check: the save is the truth. */
    public void restore(K kind, long amount) {
        if (amount > 0) held.put(kind, amount);
    }

    public long count(K kind) {
        return held.getOrDefault(kind, 0L);
    }

    public boolean holds(K kind) {
        return held.containsKey(kind);
    }

    /** The tiny blocks a kind stands as: one for each stack begun. */
    public int blocks(K kind) {
        long n = count(kind);
        int per = Math.max(1, stack.applyAsInt(kind));
        return (int) Math.min(BLOCKS, (n + per - 1) / per);
    }

    public int kinds() {
        return held.size();
    }

    public boolean isEmpty() {
        return held.isEmpty();
    }

    /** True when no kind has room for one more: every cell taken and every cell full. */
    public boolean full() {
        if (held.size() < KINDS) return false;
        for (Map.Entry<K, Long> e : held.entrySet()) if (e.getValue() < room(e.getKey())) return false;
        return true;
    }

    /** Every kind and its count, in the order the kinds came: the order of the cells on the floor. */
    public Map<K, Long> held() {
        return Collections.unmodifiableMap(held);
    }
}
