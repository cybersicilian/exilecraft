package io.github.stainlessstasis.satiscraftory.resource_scan;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A resource scan's map filter (pure rules): one ore count per chunk in a square round the scanner, {@link #UNKNOWN}
 * where the chunk was not loaded. A chunk is rich when it holds at least {@link #RICH_OVER_MEDIAN} times the median of
 * the known chunks with any ore, and at least {@link #RICH_FLOOR}: a deposit stands out from the country round it,
 * whatever the ore. Shades run from 0 (none) to {@link #SHADES} - 1 against the scan's richest chunk.
 */
public final class RichnessMap {
    public static final int UNKNOWN = -1;
    public static final double RICH_OVER_MEDIAN = 2.0;
    public static final int RICH_FLOOR = 24;
    public static final int SHADES = 5;

    private RichnessMap() {}

    /** The median count over known chunks that hold any of the ore, or 0. */
    public static int median(int[] counts) {
        int[] known = Arrays.stream(counts).filter(c -> c > 0).sorted().toArray();
        return known.length == 0 ? 0 : known[known.length / 2];
    }

    public static int richThreshold(int[] counts) {
        return Math.max(RICH_FLOOR, (int) Math.ceil(median(counts) * RICH_OVER_MEDIAN));
    }

    /** Indices of the rich chunks, richest first, at most {@code limit}. */
    public static List<Integer> richCells(int[] counts, int limit) {
        int threshold = richThreshold(counts);
        List<Integer> rich = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] >= threshold) rich.add(i);
        }
        rich.sort(Comparator.comparingInt((Integer i) -> -counts[i]).thenComparingInt(i -> i));
        return rich.size() > limit ? rich.subList(0, limit) : rich;
    }

    /**
     * A chunk's count as a scan that reads presence only reports it (#2370): {@link #UNKNOWN} and 0 as they are, any
     * ore as 1. Every chunk with the ore then shades alike and none stands out as rich (1 is under {@link #RICH_FLOOR}).
     */
    public static int presence(int count) {
        return count > 0 ? 1 : count;
    }

    /** A chunk's shade: {@link #UNKNOWN} unloaded, 0 no ore, up to SHADES - 1 for the richest. */
    public static int shade(int count, int max) {
        if (count < 0) return UNKNOWN;
        if (count == 0 || max <= 0) return 0;
        return Math.max(1, (int) Math.ceil((double) count / max * (SHADES - 1)));
    }
}
