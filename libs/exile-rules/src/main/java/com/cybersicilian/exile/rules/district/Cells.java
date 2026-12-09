package com.cybersicilian.exile.rules.district;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A set of ground cells (block columns, x and z): a 256-bit set per chunk, so a district of any shape costs little and
 * a lookup is one bit (docs/plans/districts.md § 3). Packs to a flat {@code long[]} for saves and packets: for each
 * chunk its key, then its four words. No Minecraft types.
 */
public final class Cells {
    private static final int WORDS = 4;
    private final Map<Long, long[]> chunks = new HashMap<>();
    private int size;

    private static long key(int x, int z) {
        return ((long) (x >> 4) << 32) | ((z >> 4) & 0xFFFFFFFFL);
    }

    private static int bit(int x, int z) {
        return ((z & 15) << 4) | (x & 15);
    }

    public boolean contains(int x, int z) {
        long[] w = chunks.get(key(x, z));
        if (w == null) return false;
        int b = bit(x, z);
        return (w[b >> 6] & (1L << (b & 63))) != 0;
    }

    /** Adds the cell; true when it was not there. */
    public boolean add(int x, int z) {
        long[] w = chunks.computeIfAbsent(key(x, z), k -> new long[WORDS]);
        int b = bit(x, z);
        long m = 1L << (b & 63);
        if ((w[b >> 6] & m) != 0) return false;
        w[b >> 6] |= m;
        size++;
        return true;
    }

    /** Removes the cell; true when it was there. */
    public boolean remove(int x, int z) {
        long k = key(x, z);
        long[] w = chunks.get(k);
        if (w == null) return false;
        int b = bit(x, z);
        long m = 1L << (b & 63);
        if ((w[b >> 6] & m) == 0) return false;
        w[b >> 6] &= ~m;
        size--;
        if (w[0] == 0 && w[1] == 0 && w[2] == 0 && w[3] == 0) chunks.remove(k);
        return true;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** Every cell, as (x, z). */
    public void forEach(BiConsumer<Integer, Integer> cell) {
        for (Map.Entry<Long, long[]> e : chunks.entrySet()) {
            int cx = (int) (e.getKey() >> 32), cz = (int) (long) e.getKey();
            long[] w = e.getValue();
            for (int b = 0; b < 256; b++) {
                if ((w[b >> 6] & (1L << (b & 63))) != 0) cell.accept((cx << 4) | (b & 15), (cz << 4) | (b >> 4));
            }
        }
    }

    /** The middle of the cells' bounding box, as {x, z}; {0, 0} when empty. */
    public int[] middle() {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        forEach((x, z) -> {
            box[0] = Math.min(box[0], x);
            box[1] = Math.min(box[1], z);
            box[2] = Math.max(box[2], x);
            box[3] = Math.max(box[3], z);
        });
        return isEmpty() ? new int[] {0, 0} : new int[] {(box[0] + box[2]) / 2, (box[1] + box[3]) / 2};
    }

    /** For each chunk its key, then its four words. */
    public long[] pack() {
        long[] out = new long[chunks.size() * (WORDS + 1)];
        int i = 0;
        for (Map.Entry<Long, long[]> e : chunks.entrySet()) {
            out[i++] = e.getKey();
            System.arraycopy(e.getValue(), 0, out, i, WORDS);
            i += WORDS;
        }
        return out;
    }

    public static Cells unpack(long[] packed) {
        Cells c = new Cells();
        for (int i = 0; i + WORDS < packed.length; i += WORDS + 1) {
            long[] w = Arrays.copyOfRange(packed, i + 1, i + 1 + WORDS);
            int n = 0;
            for (long word : w) n += Long.bitCount(word);
            if (n == 0) continue;
            c.chunks.put(packed[i], w);
            c.size += n;
        }
        return c;
    }
}
