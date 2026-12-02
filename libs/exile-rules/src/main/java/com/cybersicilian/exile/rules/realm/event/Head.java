package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.List;
import java.util.Optional;

/**
 * What every realm event carries: its id (from {@code nextId}), its turn, the events that caused it, where it
 * happened, the ids of the figures in it (people, houses, holdings) and its salience (how loudly it is told).
 * {@code feature} is the index of the feature of {@code where} it happened at (the ford a war crossed, the pass it was
 * fought in), empty when it has no one place in the land; {@code site} is the {@link Site} it happened at, empty only
 * when it happened nowhere in particular (docs/lore-generation.md).
 */
public record Head(long id, int turn, List<Cause> causes, LandId where, List<Long> figures, int salience,
                   Optional<Integer> feature, Optional<SiteId> site) {
    public Head {
        causes = List.copyOf(causes);
        figures = List.copyOf(figures);
    }

    public Head(long id, int turn, List<Cause> causes, LandId where, List<Long> figures, int salience) {
        this(id, turn, causes, where, figures, salience, Optional.empty(), Optional.empty());
    }

    public Head withSalience(int s) {
        return new Head(id, turn, causes, where, figures, s, feature, site);
    }

    /** This head, placed at a feature of its land. */
    public Head at(Optional<Integer> f) {
        return new Head(id, turn, causes, where, figures, salience, f, site);
    }

    /** This head, placed at a site (and the feature it lies at). */
    public Head at(Site s) {
        return new Head(id, turn, causes, where, figures, salience, s.feature(), Optional.of(s.id()));
    }

    /** This head, placed where another event happened (the plunder of a siege, at the siege's site). */
    public Head like(Head o) {
        return new Head(id, turn, causes, where, figures, salience, o.feature, o.site);
    }

    /** This head, naming a site (one this event makes, so not yet in the ledger). */
    public Head in(SiteId s) {
        return new Head(id, turn, causes, where, figures, salience, feature, Optional.of(s));
    }
}
