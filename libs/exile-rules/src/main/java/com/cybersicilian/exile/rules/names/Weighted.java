package com.cybersicilian.exile.rules.names;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** An immutable list drawn from by weight. Order is kept, so the same seed draws the same item. */
public final class Weighted<T> {
    private final List<T> items;
    private final double[] cumulative;

    private Weighted(List<T> items, double[] cumulative) {
        this.items = List.copyOf(items);
        this.cumulative = cumulative;
    }

    /** Every item equally likely. */
    public static <T> Weighted<T> uniform(List<T> items) {
        double[] c = new double[items.size()];
        for (int i = 0; i < c.length; i++) c[i] = i + 1;
        return new Weighted<>(items, c);
    }

    /** Items by weight, in the map's order; weights at or below zero drop the item. */
    public static <T> Weighted<T> of(Map<T, Double> weights) {
        List<T> items = new ArrayList<>();
        List<Double> sums = new ArrayList<>();
        double sum = 0;
        for (Map.Entry<T, Double> e : weights.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            sum += e.getValue();
            items.add(e.getKey());
            sums.add(sum);
        }
        double[] c = new double[sums.size()];
        for (int i = 0; i < c.length; i++) c[i] = sums.get(i);
        return new Weighted<>(items, c);
    }

    public T pick(RandomGenerator r) {
        if (items.isEmpty()) throw new IllegalStateException("nothing to pick from");
        double at = r.nextDouble() * cumulative[cumulative.length - 1];
        int lo = 0, hi = cumulative.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cumulative[mid] > at) hi = mid;
            else lo = mid + 1;
        }
        return items.get(lo);
    }

    public List<T> items() {
        return items;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public int size() {
        return items.size();
    }
}
