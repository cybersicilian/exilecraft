package com.cybersicilian.exile.rules.annals;

import java.util.ArrayList;
import java.util.List;

/**
 * A timeline cut into equal stretches of years: how many events each holds that someone knows, has glimpsed, or has yet
 * to find. Two timelines cut the same way (what happened here, and everywhere) line up.
 */
public record Timeline(long first, long last, List<Bin> bins) {
    /** One year's tally. */
    public record Year(long year, int known, int glimpsed, int total) {}

    /** The years {@code from} to {@code to}, both in it. */
    public record Bin(long from, long to, int known, int glimpsed, int total) {
        public int blank() {
            return Math.max(0, total - known - glimpsed);
        }

        public boolean holds(long year) {
            return year >= from && year <= to;
        }
    }

    /** Cuts the years {@code first} to {@code last} into at most {@code most} stretches and fills them. */
    public static Timeline cut(List<Year> years, long first, long last, int most) {
        long span = Math.max(1, last - first + 1);
        long width = Math.max(1, (span + Math.max(1, most) - 1) / Math.max(1, most));
        int n = (int) ((span + width - 1) / width);
        int[][] sums = new int[n][3];
        for (Year y : years) {
            if (y.year() < first || y.year() > last) continue;
            int[] s = sums[(int) ((y.year() - first) / width)];
            s[0] += y.known();
            s[1] += y.glimpsed();
            s[2] += y.total();
        }
        List<Bin> bins = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            long from = first + i * width;
            bins.add(new Bin(from, Math.min(last, from + width - 1), sums[i][0], sums[i][1], sums[i][2]));
        }
        return new Timeline(first, last, List.copyOf(bins));
    }

    /** The most events any one stretch holds. */
    public int tallest() {
        return bins.stream().mapToInt(b -> Math.max(b.total(), b.known() + b.glimpsed())).max().orElse(0);
    }
}
