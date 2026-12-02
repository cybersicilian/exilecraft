package com.cybersicilian.exile.rules.story;

import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What a player's character is known for (docs/exile-ai.md § Relationships, #1696): the tally of their deeds and the one
 * epithet it has earned them. After each ending, the heaviest {@link Epithet.Rule} the tally meets is the name, unless
 * the name they bear already weighs as much: a weightier deed replaces it, a lighter one never does.
 */
public record Renown(UUID player, Map<Deed.Kind, Integer> tally, Optional<Epithet> epithet) {
    public Renown {
        EnumMap<Deed.Kind, Integer> t = new EnumMap<>(Deed.Kind.class);
        t.putAll(tally);
        tally = Collections.unmodifiableMap(t);
    }

    public static Renown none(UUID player) {
        return new Renown(player, Map.of(), Optional.empty());
    }

    public Renown after(List<Deed> deeds, List<Epithet.Rule> table) {
        EnumMap<Deed.Kind, Integer> t = new EnumMap<>(Deed.Kind.class);
        t.putAll(tally);
        deeds.forEach(d -> t.merge(d.kind(), 1, Integer::sum));
        Optional<Epithet> best = table.stream().filter(r -> r.met(t)).map(Epithet.Rule::epithet)
                .max(Comparator.comparingInt(Epithet::weight).thenComparing(Epithet::key, Comparator.reverseOrder()));
        Optional<Epithet> name = best.filter(b -> epithet.map(c -> b.weight() > c.weight()).orElse(true))
                .or(() -> epithet);
        return new Renown(player, t, name);
    }
}
