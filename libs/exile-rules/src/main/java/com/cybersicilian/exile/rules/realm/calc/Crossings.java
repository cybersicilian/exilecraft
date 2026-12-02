package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * How a war reaches a land (docs/lore-generation.md rule 1): through which of its links, so at which ford or pass the
 * fight is and how much the crossing favours the defender. An attacker comes in from the neighbour nearest its own
 * lands, by the easiest crossing among those. Pure.
 */
public final class Crossings {
    private Crossings() {
    }

    /** The link into {@code target} from the attacker's lands; empty when the target is one of them or has no links. */
    public static Optional<Land.Link> into(Geo geo, LandId target, List<LandId> from) {
        if (from.contains(target)) return Optional.empty();
        return geo.land(target).links().stream().min(Comparator
                .comparingInt((Land.Link l) -> from.stream().mapToInt(f -> geo.hops(l.to(), f)).min().orElse(Geo.FAR))
                .thenComparingInt(l -> l.crossing().defence())
                .thenComparing(Land.Link::to));
    }

    /** The defence a crossing lends, permille (1000 over open ground or with no crossing). */
    public static int defence(Optional<Land.Link> link) {
        return link.map(l -> l.crossing().defence()).orElse(1000);
    }
}
