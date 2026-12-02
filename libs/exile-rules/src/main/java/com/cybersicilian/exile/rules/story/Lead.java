package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A questline the ledger offers before the director chooses: a hook, an archetype, its cast and the arc shapes its
 * facts fit. {@code subject} names the fact it is about (a feud, a title, an heirloom), so two hooks on one fact
 * become one questline; {@code weight} is how strongly the history asks for it.
 */
public record Lead(Hook hook, Archetype archetype, String subject, List<Cast> cast, List<ArcShape> shapes,
                   int weight) {
    public Lead {
        cast = List.copyOf(cast);
        shapes = List.copyOf(shapes);
        if (shapes.isEmpty()) throw new IllegalArgumentException("a lead fits at least one shape: " + subject);
    }

    public Optional<Ref> role(Role r) {
        return cast.stream().filter(c -> c.role() == r).map(Cast::ref).findFirst();
    }

    public boolean has(Role r) {
        return role(r).isPresent();
    }

    /** The patron's house: who the questline is for, which the director spreads them over. */
    public HouseId patronHouse(StoryWorld w) {
        return w.houseOf(((Ref.PersonRef) role(Role.PATRON).orElseThrow()).id()).orElseThrow();
    }

    /** Roles filled in order, an empty optional leaving the role out. */
    static final class Casting {
        private final Map<Role, Ref> m = new EnumMap<>(Role.class);

        Casting put(Role r, Ref x) {
            m.put(r, x);
            return this;
        }

        Casting put(Role r, Optional<? extends Ref> x) {
            x.ifPresent(v -> m.put(r, v));
            return this;
        }

        boolean has(Role r) {
            return m.containsKey(r);
        }

        List<Cast> list() {
            return m.entrySet().stream().map(e -> new Cast(e.getKey(), e.getValue())).toList();
        }
    }
}
