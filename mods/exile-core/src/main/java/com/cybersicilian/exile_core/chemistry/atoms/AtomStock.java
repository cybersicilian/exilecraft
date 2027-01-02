package com.cybersicilian.exile_core.chemistry.atoms;

import java.util.Map;
import java.util.TreeMap;

/** One vault, one pool of space. Each operation commits a complete bill on the server thread. */
final class AtomStock {
    private final Map<String, Long> counts = new TreeMap<>();
    private long used;

    long used() { return used; }
    long get(String symbol) { return counts.getOrDefault(symbol, 0L); }
    Map<String, Long> entries() { return Map.copyOf(counts); }

    void restore(String symbol, long amount) {
        if (amount <= 0 || counts.containsKey(symbol)) throw new IllegalArgumentException(symbol);
        used = Math.addExact(used, amount);
        counts.put(symbol, amount);
    }

    long available(AtomRecipe recipe) {
        long batches = Long.MAX_VALUE;
        for (var part : recipe.atoms().entrySet()) {
            batches = Math.min(batches, get(part.getKey()) / part.getValue());
        }
        return batches;
    }

    boolean deposit(AtomRecipe recipe, long capacity) {
        if (recipe.size() > capacity - used) return false;
        recipe.atoms().forEach((symbol, amount) -> counts.merge(symbol, amount.longValue(), Long::sum));
        used += recipe.size();
        return true;
    }

    boolean withdraw(AtomRecipe recipe) {
        if (available(recipe) == 0) return false;
        recipe.atoms().forEach((symbol, amount) -> {
            long left = get(symbol) - amount;
            if (left == 0) counts.remove(symbol);
            else counts.put(symbol, left);
        });
        used -= recipe.size();
        return true;
    }
}
