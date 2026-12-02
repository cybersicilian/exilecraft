package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Where a people settles (docs/lore-generation.md rule 1): a site's appeal is what the people wants of the feature it
 * sits on ({@link Culture#settlesBy}, a ford before open ground for Settlers, an ore body for the Artificers), then
 * whether the land is of a kind it prefers. Founding (step 11) and the founding seats ({@code Genesis.seats}) both
 * read it, so a history's seats and hamlets stand where its peoples would choose to live. Pure; ties go to the lower land id and slot index.
 */
public final class Settling {
    /** One appeal point of a wanted feature outweighs a preferred land kind. */
    private static final int FEATURE = 10;

    private Settling() {
    }

    /** A free site and its land. */
    public record Site(Land land, Land.SiteSlot slot) {
        public Optional<Feature> feature() {
            return slot.feature().map(land::feature);
        }
    }

    public static int appeal(Culture cu, Land land, Land.SiteSlot slot) {
        int want = slot.feature().map(i -> cu.wants(land.feature(i).kind())).orElse(0);
        return want * FEATURE + (cu.prefers().contains(land.kindTag()) ? 1 : 0);
    }

    /** The land's most appealing free site for this people, if it has one. */
    public static Optional<Land.SiteSlot> bestSlot(Culture cu, Land land) {
        return bestSlot(cu, land, (l, s) -> true);
    }

    /** The land's most appealing free site for this people among those {@code open} allows. */
    public static Optional<Land.SiteSlot> bestSlot(Culture cu, Land land, BiPredicate<Land, Land.SiteSlot> open) {
        Land.SiteSlot best = null;
        for (Land.SiteSlot s : land.freeSites()) {
            if (open.test(land, s) && (best == null || appeal(cu, land, s) > appeal(cu, land, best))) best = s;
        }
        return Optional.ofNullable(best);
    }

    /** The best site on any of these lands, by appeal, then land id. */
    public static Optional<Site> best(Culture cu, List<Land> lands) {
        return best(cu, lands, (l, s) -> true);
    }

    /** The best site on any of these lands among those {@code open} allows, by appeal, then land id. */
    public static Optional<Site> best(Culture cu, List<Land> lands, BiPredicate<Land, Land.SiteSlot> open) {
        return lands.stream()
                .flatMap(l -> bestSlot(cu, l, open).map(s -> new Site(l, s)).stream())
                .min(Comparator.comparingInt((Site s) -> -appeal(cu, s.land(), s.slot())).thenComparing(s -> s.land().id()));
    }
}
