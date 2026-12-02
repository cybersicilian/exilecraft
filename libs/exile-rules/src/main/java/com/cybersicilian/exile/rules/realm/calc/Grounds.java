package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.List;
import java.util.Optional;

/**
 * Where the history puts the places it keeps rather than lives in (docs/lore-generation.md rule 2): crypts and vaults
 * in a land's cave, a people's shrine at the feature it wants most. Pure; ties go to the lower land id and feature.
 */
public final class Grounds {
    private Grounds() {
    }

    /** A feature of a land, by index. */
    public record Spot(Land land, int feature) {
    }

    /** The land's first cave, where the dead and the hoards are kept; empty when it has none. */
    public static Optional<Integer> cave(Land land) {
        for (int i = 0; i < land.features().size(); i++) if (land.feature(i).is(Feature.Kind.CAVE)) return Optional.of(i);
        return Optional.empty();
    }

    /** The feature on these lands the people wants most ({@link Culture#settlesBy}); empty when it wants none of them. */
    public static Optional<Spot> holiest(Culture cu, List<Land> lands) {
        Spot best = null;
        int want = 0;
        for (Land l : lands) {
            for (int i = 0; i < l.features().size(); i++) {
                int w = cu.wants(l.feature(i).kind());
                if (w > want || (w == want && w > 0 && l.id().compareTo(best.land().id()) < 0)) {
                    best = new Spot(l, i);
                    want = w;
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
