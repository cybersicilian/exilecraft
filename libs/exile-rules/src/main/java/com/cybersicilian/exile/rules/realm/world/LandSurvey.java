package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.List;

/**
 * A world's lands as whoever surveys the map found them, with what the rules leave out: where each land and each of
 * its free sites is, in blocks. Land ids are places in {@link #lands}. {@code rings} names the rings a land's index
 * counts in.
 */
public record LandSurvey(List<Land> lands, List<Spot> middles, List<List<Spot>> slots, List<String> rings) {
    /** A column on the map. */
    public record Spot(int x, int z) {
    }

    public LandSurvey {
        lands = List.copyOf(lands);
        middles = List.copyOf(middles);
        slots = slots.stream().map(List::copyOf).toList();
        rings = List.copyOf(rings);
        for (int i = 0; i < lands.size(); i++) {
            if (lands.get(i).id().v() != i) throw new IllegalArgumentException("land " + i + " is out of place");
            if (slots.get(i).size() != lands.get(i).freeSites().size()) throw new IllegalArgumentException("land " + i + " lacks a site's place");
        }
    }

    /** The middle of a land; the map's own middle for nowhere in particular. */
    public Spot middle(LandId land) {
        return land.v() >= 0 && land.v() < middles.size() ? middles.get(land.v()) : new Spot(0, 0);
    }

    /** Where a site stands: its free site, the feature it lies at, or its land's middle. */
    public Spot at(Site s) {
        if (s.land().v() < 0 || s.land().v() >= lands.size()) return middle(s.land());
        List<Spot> of = slots.get(s.land().v());
        if (s.slot().isPresent() && s.slot().get() < of.size()) return of.get(s.slot().get());
        return s.feature().map(i -> {
            Feature f = lands.get(s.land().v()).feature(i);
            return new Spot(f.x(), f.z());
        }).orElseGet(() -> middle(s.land()));
    }
}
