package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;

/**
 * What every realm event carries: its id (from {@code nextId}), its turn, the events that caused it, where it
 * happened, the ids of the figures in it (people, houses, holdings) and its salience (how loudly it is told).
 */
public record Head(long id, int turn, List<Cause> causes, LandId where, List<Long> figures, int salience) {
    public Head {
        causes = List.copyOf(causes);
        figures = List.copyOf(figures);
    }

    public Head withSalience(int s) {
        return new Head(id, turn, causes, where, figures, s);
    }
}
