package com.cybersicilian.exile.rules.character;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Prices and class replacements, shared by the authoritative catalog and the creation preview. */
public record TraitRules(Map<String, Integer> points, Map<String, String> substitutes,
                         Map<String, Set<String>> exclusions) {
    public TraitRules(Map<String, Integer> points, Map<String, String> substitutes) {
        this(points, substitutes, Map.of());
    }

    public boolean conflicts(String id, String other) {
        return exclusions.getOrDefault(id, Set.of()).contains(other);
    }

    public boolean conflicts(String id, Collection<String> held) {
        return exclusions.containsKey(id) && held.stream().anyMatch(exclusions.get(id)::contains);
    }

    public boolean barred(String id, String boon, String flaw) {
        return conflicts(id, boon) || conflicts(id, flaw);
    }

    public boolean compatible(Collection<String> boons, Collection<String> flaws) {
        for (String id : boons) if (conflicts(id, boons) || conflicts(id, flaws)) return false;
        for (String id : flaws) if (conflicts(id, flaws)) return false;
        return true;
    }

    public static final TraitRules STANDARD = new TraitRules(Map.of(), Map.of());

    public TraitRules {
        var symmetric = new HashMap<String, Set<String>>();
        exclusions.forEach((id, others) -> {
            for (String other : others) {
                if (id.equals(other)) throw new IllegalArgumentException("Self exclusion " + id);
                symmetric.computeIfAbsent(id, k -> new HashSet<>()).add(other);
                symmetric.computeIfAbsent(other, k -> new HashSet<>()).add(id);
            }
        });
        symmetric.replaceAll((key, value) -> Set.copyOf(value));
        exclusions = Map.copyOf(symmetric);
        points = Map.copyOf(points);
        substitutes = Map.copyOf(substitutes);
        for (int value : points.values()) {
            if (value < 1 || value > 2) throw new IllegalArgumentException("Expected one or two trait points");
        }
        for (var pair : substitutes.entrySet()) {
            if (!points.getOrDefault(pair.getKey(), 1).equals(points.getOrDefault(pair.getValue(), 1))) {
                throw new IllegalArgumentException("Unequal substitution for " + pair.getKey());
            }
        }
    }

    public int value(String id) { return points.getOrDefault(id, 1); }

    public int total(Collection<String> picks) {
        int sum = 0;
        for (String id : picks) sum += value(id);
        return sum;
    }

    /** A species already carrying or immune to its class price pays the listed alternative. */
    public String classFlaw(String id, Predicate<String> spared) {
        return spared.test(id) ? substitutes.getOrDefault(id, id) : id;
    }

    public record Roll(List<String> boons, List<String> flaws) {}

    /**
     * The caller shuffles the two eligible pools. Try two boons before one, keeping shuffled order within each
     * count. Prefer exact payment. Two normal flaws and a single severe one are both possible payments for two.
     * Pools may be small in a custom pack. Only the two slots on each side are ever searched.
     */
    public Roll roll(int innate, List<String> boons, int boonSlots, List<String> flaws, int flawSlots) {
        List<List<String>> payments = new ArrayList<>();
        payments.add(List.of());
        if (flawSlots > 0) for (int i = 0; i < flaws.size(); i++) {
            payments.add(List.of(flaws.get(i)));
            if (flawSlots > 1) for (int k = i + 1; k < flaws.size(); k++) {
                if (!conflicts(flaws.get(i), flaws.get(k))) payments.add(List.of(flaws.get(i), flaws.get(k)));
            }
        }
        // Stable sort leaves equally priced choices in random order.
        payments.sort(java.util.Comparator.comparingInt(this::total));
        if (boonSlots > 1) {
            for (int i = 0; i < boons.size(); i++) {
                for (int k = i + 1; k < boons.size(); k++) {
                    var pair = List.of(boons.get(i), boons.get(k));
                    var roll = pay(pair, innate, payments);
                    if (roll != null) return roll;
                }
            }
        }
        if (boonSlots > 0) for (String id : boons) {
            var roll = pay(List.of(id), innate, payments);
            if (roll != null) return roll;
        }
        return new Roll(List.of(), List.of());
    }

    private Roll pay(List<String> chosen, int innate, List<List<String>> payments) {
        int needed = total(chosen) - innate;
        for (List<String> payment : payments) {
            if (total(payment) >= needed && compatible(chosen, payment)) return new Roll(chosen, payment);
        }
        return null;
    }
}
