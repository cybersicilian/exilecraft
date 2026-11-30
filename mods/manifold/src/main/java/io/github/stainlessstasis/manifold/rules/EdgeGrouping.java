package io.github.stainlessstasis.manifold.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * Which of the engine's edges serve one foreign line (#1144): the connected groups of edges, where two edges connect
 * when {@code near} says so (the network uses "same dimension, within the line radius on every axis"). Chained, so a
 * line whose edges each sit within the radius of the next is one group however long it is. Pairwise, which is cheap
 * for the edges other mods touch (hundreds) and runs only when that set changes. No Minecraft types.
 */
public final class EdgeGrouping {
    private EdgeGrouping() {}

    /** The groups in first-seen order, each in input order. */
    public static <T> List<List<T>> group(List<T> edges, BiPredicate<T, T> near) {
        int n = edges.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (!near.test(edges.get(i), edges.get(j))) continue;
                int a = root(parent, i), b = root(parent, j);
                if (a != b) parent[Math.max(a, b)] = Math.min(a, b);
            }
        }
        Map<Integer, List<T>> groups = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) groups.computeIfAbsent(root(parent, i), unused -> new ArrayList<>()).add(edges.get(i));
        return new ArrayList<>(groups.values());
    }

    /** Chebyshev distance: within {@code radius} blocks on every axis. */
    public static boolean within(int radius, int x1, int y1, int z1, int x2, int y2, int z2) {
        return Math.abs(x1 - x2) <= radius && Math.abs(y1 - y2) <= radius && Math.abs(z1 - z2) <= radius;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }
}
