package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.List;
import java.util.Optional;

/**
 * A title on the land. A barony holds one land (a region); a duchy or kingdom holds none directly and is made of its
 * vassals. Opinion is the holding's opinion of its liege (-100..100); {@code lowSeasons} counts seasons at -50 or
 * worse, {@code outgrowSeasons} seasons it has outgrown its liege while unhappy. The tithe rate is in permille.
 */
public record Holding(HoldingId id, Rank rank, List<LandId> lands, Optional<HoldingId> liege,
                      Optional<PersonId> holder, CultureId culture, int opinion, int lowSeasons,
                      int titheRatePermille, int legitimacy, boolean chartered, int outgrowSeasons) {
    public Holding {
        lands = List.copyOf(lands);
    }

    public Holding withHolder(Optional<PersonId> h, int legit) {
        return new Holding(id, rank, lands, liege, h, culture, opinion, lowSeasons, titheRatePermille, legit, chartered,
                outgrowSeasons);
    }

    /** A new liege: opinion restarts, the counters reset, the tithe is the new liege's. */
    public Holding withLiege(Optional<HoldingId> l, int op, int rate) {
        return new Holding(id, rank, lands, l, holder, culture, op, 0, rate, legitimacy, chartered, 0);
    }

    public Holding withDrift(int op, int low, int outgrow) {
        return new Holding(id, rank, lands, liege, holder, culture, op, low, titheRatePermille, legitimacy, chartered,
                outgrow);
    }

    public Holding withRate(int rate) {
        return new Holding(id, rank, lands, liege, holder, culture, opinion, lowSeasons, rate, legitimacy, chartered,
                outgrowSeasons);
    }
}
