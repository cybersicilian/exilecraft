package com.cybersicilian.exile.rules.bestiary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The creatures of one species that a list nests together: the parent form and its variants.
 *
 * @param species the binomial they share; a creature the Systema does not name is alone under its own id
 * @param parent  the form the others are variants of; empty when none of them is
 * @param members all of them, in the order they were given
 */
public record Variants(String species, Optional<String> parent, List<String> members) {
    public Variants { members = List.copyOf(members); }

    /** Nests entity ids by species, in the order each species first comes. */
    public static List<Variants> of(List<String> ids, Systema systema) {
        Map<String, List<String>> by = new LinkedHashMap<>();
        for (String id : ids) by.computeIfAbsent(systema.taxon(id).map(Taxon::binomial).orElse(id), k -> new ArrayList<>()).add(id);
        return by.entrySet().stream().map(e -> new Variants(e.getKey(), parent(e.getValue(), systema), e.getValue())).toList();
    }

    /**
     * The parent among one species: the only one that is no subspecies; else vanilla's; else the one whose own id the
     * others' build on (a spongy moth and its male). Two mods' takes on one animal have no parent.
     */
    private static Optional<String> parent(List<String> members, Systema systema) {
        List<String> full = members.stream().filter(id -> systema.taxon(id).map(Taxon::subspecies).filter(s -> !s.isEmpty()).isEmpty()).toList();
        if (members.size() == 1 || full.size() == 1) return Optional.of(full.isEmpty() ? members.get(0) : full.get(0));
        List<String> pool = full.isEmpty() ? members : full;
        List<String> vanilla = pool.stream().filter(id -> id.startsWith("minecraft:")).toList();
        if (vanilla.size() == 1 || !vanilla.isEmpty() && !full.isEmpty()) return vanilla.stream().min(Comparator.comparingInt(String::length));
        List<String> roots = pool.stream().filter(id -> members.stream().allMatch(o -> o.equals(id) || !path(o).equals(path(id)) && path(o).contains(path(id)))).toList();
        return roots.size() == 1 ? Optional.of(roots.get(0)) : Optional.empty();
    }

    private static String path(String id) { return id.substring(id.indexOf(':') + 1); }
}
