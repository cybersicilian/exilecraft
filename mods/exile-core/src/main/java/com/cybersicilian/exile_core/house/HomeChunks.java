package com.cybersicilian.exile_core.house;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Broad phase for point queries. The caller still checks height, rooms and permissions.
 * Keep unusually large or malformed save bounds in a short fallback list instead of expanding them. */
final class HomeChunks<T> {
    private record Cell(String dimension, int x, int z) {}
    private final Map<Cell, List<T>> cells = new HashMap<>();
    private final Map<String, List<T>> wide = new HashMap<>();

    void add(String dim, int x0, int z0, int x1, int z1, int margin, T value) {
        int left = (int) (((long) x0 - margin) >> 4), right = (int) (((long) x1 + margin) >> 4);
        int top = (int) (((long) z0 - margin) >> 4), bottom = (int) (((long) z1 + margin) >> 4);
        if (left > right || top > bottom || (right - left + 1L) * (bottom - top + 1L) > 256) {
            wide.computeIfAbsent(dim, k -> new ArrayList<>()).add(value);
            return;
        }
        for (int x = left; x <= right; x++) for (int z = top; z <= bottom; z++)
            cells.computeIfAbsent(new Cell(dim, x, z), k -> new ArrayList<>()).add(value);
    }

    List<T> candidates(String dim, int x, int z) {
        var local = cells.getOrDefault(new Cell(dim, x >> 4, z >> 4), List.of());
        var extra = wide.get(dim);
        if (extra == null) return local;
        var both = new ArrayList<>(local);
        both.addAll(extra);
        return both;
    }
}
