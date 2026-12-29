package com.cybersicilian.exile.rules.character;

import com.cybersicilian.exile.rules.Background;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;

/** One shuffled order per new sleeper. Filtering before the limit replaces ineligible traits without a reroll. */
public record TraitDraw(List<String> boons, List<String> flaws) {
    public static final int CHOICES = 10;

    public static TraitDraw deal(Creation.Catalog catalog, long seed) {
        Random random = new Random(seed);
        var boons = new ArrayList<>(catalog.feats());
        var flaws = new ArrayList<>(catalog.flaws().keySet());
        // Data packs and map copies need not iterate in the same order after a restart.
        Collections.sort(boons);
        Collections.sort(flaws);
        Collections.shuffle(boons, random);
        Collections.shuffle(flaws, random);
        flaws.removeIf(id -> !catalog.flaws().get(id).pickable());
        // Related alternatives stand for a single choice. Keep the first shuffled variant.
        var families = new java.util.HashSet<String>();
        flaws.removeIf(id -> {
            String family = catalog.flaws().get(id).family();
            return !family.isEmpty() && !families.add(family);
        });
        Collections.shuffle(flaws, random); // Give each family the same odds as a single flaw.
        // A prefix covers even the most restrictive class and species. Retain summary lines past it.
        var fixed = new java.util.HashSet<String>(catalog.traits().substitutes().values());
        for (Background b : catalog.backgrounds().values()) {
            fixed.add(b.boon());
            fixed.add(b.flaw());
        }
        int most = fixed.stream().mapToInt(id -> catalog.traits().exclusions().getOrDefault(id, java.util.Set.of()).size())
                .max().orElse(0);
        int reserve = CHOICES + 1 + 2 * most;
        var spared = new java.util.HashMap<String, Integer>();
        for (String id : flaws) for (String species : catalog.flaws().get(id).spares()) spared.merge(species, 1, Integer::sum);
        int end = reserve + spared.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (boons.size() > reserve) boons.subList(reserve, boons.size()).removeIf(id -> !fixed.contains(id));
        if (flaws.size() > end) flaws.subList(end, flaws.size()).removeIf(id -> !fixed.contains(id));
        return new TraitDraw(List.copyOf(boons), List.copyOf(flaws));
    }

    public static <T> List<T> choices(List<T> ranked, Function<T, String> id, String own, Predicate<String> spared) {
        return ranked.stream().filter(t -> !id.apply(t).equals(own) && !spared.test(id.apply(t))).limit(CHOICES).toList();
    }

    public Optional<String> problem(Sheet sheet, Creation.Catalog catalog) {
        var problem = Creation.problem(sheet, catalog);
        if (problem.isPresent()) return problem;
        Background b = catalog.backgrounds().get(sheet.background());
        String own = catalog.classFlaw(b, sheet.species());
        Predicate<String> barred = id -> catalog.traits().barred(id, b.boon(), own);
        if (!choices(boons, Function.identity(), b.boon(), barred).containsAll(sheet.boons())) return Optional.of("boon");
        if (!choices(flaws, Function.identity(), own, barred.or(id -> !catalog.flaws().get(id).pickable(sheet.species())))
                .containsAll(sheet.flaws())) return Optional.of("flaw");
        return Optional.empty();
    }
}
