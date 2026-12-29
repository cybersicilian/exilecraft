package com.cybersicilian.exile_core.recipes;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Only revisit known recipes whose inputs changed. Cap the index for large tags and custom
 * screen fills, which may depend on more than the listed inputs. */
final class RecipeInputs {
    private final Map<String, IntArrayList> uses = new HashMap<>();
    private final BitSet broad = new BitSet();
    private final BitSet dirty = new BitSet();

    void uses(int recipe, String key) {
        uses.computeIfAbsent(key, ignored -> new IntArrayList(2)).add(recipe);
    }

    void broad(int recipe) { broad.set(recipe); }

    void changed(Map<String, Integer> before, Map<String, Integer> after) {
        dirty.or(broad);
        before.forEach((key, n) -> { if (!Objects.equals(n, after.get(key))) mark(key); });
        after.forEach((key, n) -> { if (!before.containsKey(key)) mark(key); });
    }

    private void mark(String key) {
        IntArrayList indices = uses.get(key);
        if (indices != null) for (int i = 0; i < indices.size(); i++) dirty.set(indices.getInt(i));
    }

    boolean pending() { return !dirty.isEmpty(); }

    int poll() {
        int index = dirty.nextSetBit(0);
        if (index >= 0) dirty.clear(index);
        return index;
    }
}
