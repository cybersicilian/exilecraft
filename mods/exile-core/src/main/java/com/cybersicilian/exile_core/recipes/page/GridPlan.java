package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile.rules.station.Bill;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** One stackable choice per cell. A source can cover only whole cells at the requested batch size. */
record GridPlan(int sets, List<String> choices) {
    static GridPlan choose(List<List<String>> cells, Map<String, Integer> carried,
                           Map<String, Integer> nearby, Map<String, Integer> limits, int max) {
        var keys = cells.stream().flatMap(List::stream).distinct()
                .sorted(Comparator.comparingInt((String key) -> carried.getOrDefault(key, 0)).reversed()).toList();
        GridPlan best = new GridPlan(0, List.of());
        if (keys.isEmpty() || cells.stream().anyMatch(List::isEmpty)) return best;
        int[] capacity = new int[keys.size()];
        while (best.sets < max) {
            int n = (best.sets + max + 1) / 2;
            for (int i = 0; i < keys.size(); i++) {
                String key = keys.get(i);
                long have = (long) carried.getOrDefault(key, 0) + nearby.getOrDefault(key, 0);
                capacity[i] = limits.getOrDefault(key, 0) < n ? 0 : (int) Math.min(cells.size(), have / n);
            }
            int[] assignment = Bill.pick(cells.size(), capacity, (cell, item) -> cells.get(cell).contains(keys.get(item)));
            if (assignment == null) max = n - 1;
            else best = new GridPlan(n, Arrays.stream(assignment).mapToObj(keys::get).toList());
        }
        return best;
    }
}
