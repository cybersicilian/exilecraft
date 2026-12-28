package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** A reloadable food table can replace this index without rewriting the items in a meal or a save. */
public final class DishFamilies {
    private final Map<String, String> family;
    private final Map<String, List<String>> members = new HashMap<>();

    public DishFamilies(Map<String, String> groups) {
        family = Map.copyOf(groups);
        family.forEach((item, group) -> members.computeIfAbsent(group, k -> new ArrayList<>()).add(item));
        members.values().forEach(list -> list.sort(String::compareTo));
    }

    /** Return an item ID even when the data uses a family name that resembles an unrelated ID. */
    public String key(String item) {
        String group = family.get(item);
        return group == null ? item : members.get(group).getFirst();
    }

    public boolean seen(String item, Predicate<String> known) {
        String group = family.get(item);
        if (group == null) return known.test(item);
        for (String sibling : members.get(group)) if (known.test(sibling)) return true;
        return false;
    }

    /**
     * Keep each tasted item. A family earns its best tier once. Existing saves may have paid
     * more than one sibling already. Leave those rewards in place and upgrade only the best.
     */
    public boolean taste(Map<String, FoodTier> tasted, Map<String, FoodTier> paid, String item, FoodTier tier) {
        if (!tier.isDish()) return false;
        tasted.merge(item, tier, (a, b) -> a.ordinal() >= b.ordinal() ? a : b);
        String winner = item;
        String group = family.get(item);
        if (group != null) {
            for (String sibling : members.get(group)) {
                if (paid.getOrDefault(sibling, FoodTier.RAW).ordinal()
                        > paid.getOrDefault(winner, FoodTier.RAW).ordinal()) winner = sibling;
            }
        }
        FoodTier best = paid.get(winner);
        if (best == null || best.ordinal() < tier.ordinal()) paid.put(winner, tier);
        return best == null;
    }
}
