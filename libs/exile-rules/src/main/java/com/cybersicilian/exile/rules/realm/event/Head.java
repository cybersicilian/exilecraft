package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;
import java.util.Optional;

/**
 * What every realm event carries: its id (from {@code nextId}), its turn, the events that caused it, where it
 * happened, the ids of the figures in it (people, houses, holdings) and its salience (how loudly it is told).
 * {@code feature} is the index of the feature of {@code where} it happened at (the ford a war crossed, the pass it was
 * fought in), empty when it has no one place in the land (docs/lore-generation.md).
 */
public record Head(long id, int turn, List<Cause> causes, LandId where, List<Long> figures, int salience,
                   Optional<Integer> feature) {
    public Head {
        causes = List.copyOf(causes);
        figures = List.copyOf(figures);
    }

    public Head(long id, int turn, List<Cause> causes, LandId where, List<Long> figures, int salience) {
        this(id, turn, causes, where, figures, salience, Optional.empty());
    }

    public Head withSalience(int s) {
        return new Head(id, turn, causes, where, figures, s, feature);
    }

    /** This head, placed at a feature of its land. */
    public Head at(Optional<Integer> f) {
        return new Head(id, turn, causes, where, figures, salience, f);
    }
}
