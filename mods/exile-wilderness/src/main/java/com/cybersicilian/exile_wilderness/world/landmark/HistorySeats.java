package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile_core.api.RealmSites;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Which of the history's sites a people's landmark stands on (#1685, #3278): its seat, the house seat a landed people
 * built (the Settlers', the Hollowed's) or a landless order's house (the Starwatch's), or any ledger site matching a
 * landmark kind's {@link LandmarkKind#stands()}. A landmark set with {@code "seat"} or {@code "stands"}
 * (LandmarkPlacement) stands its guaranteed copies at matching sites inside its ring, and the structure there bears the
 * site's name and account. Pure: the sites are passed in.
 */
public final class HistorySeats {
    /** How near a structure's chunk must be to a seat to stand on it: the placement's steer radius (160) and a chunk. */
    public static final int NEAR = 192;
    /** Minimum spacing between two sites steered onto by the same landmark set, so copies never share a site. */
    public static final int DISTINCT = NEAR * 2;

    private static final Comparator<RealmSites.Placed> ORDER = Comparator
            .comparing((RealmSites.Placed p) -> !p.site().standing())
            .thenComparingInt(p -> p.site().made().turn())
            .thenComparingInt(p -> p.site().id().v());

    /** For storied landmarks: sites with an account first, then those with Chronicle lines or a fall, then oldest. */
    private static final Comparator<RealmSites.Placed> SITE_ORDER = Comparator
            .comparing((RealmSites.Placed p) -> p.account().isEmpty())
            .thenComparing((RealmSites.Placed p) -> p.account().map(a -> a.lines().isEmpty() && a.fell().isEmpty()).orElse(true))
            .thenComparingInt(p -> p.site().made().turn())
            .thenComparingInt(p -> p.site().id().v());

    private HistorySeats() {
    }

    /** The people's seat whose spot lies between {@code inner} and {@code outer} blocks of the map's middle. */
    public static Optional<RealmSites.Placed> seat(RealmSites sites, String people, int inner, int outer) {
        return sites.sites().stream().filter(p -> isSeat(p, people)).filter(p -> {
            double r = Math.hypot(p.at().x(), p.at().z());
            return r >= inner && r <= outer;
        }).min(ORDER);
    }

    /**
     * Up to {@code limit} distinct sites of {@code kinds} built by {@code people} whose spots lie between {@code inner}
     * and {@code outer} blocks of the map's middle, each at least {@link #DISTINCT} blocks from the rest (#3278).
     */
    public static List<RealmSites.Placed> sites(RealmSites sites, String people, Set<Site.Kind> kinds,
                                                int inner, int outer, int limit) {
        if (kinds.isEmpty() || limit <= 0) return List.of();
        List<RealmSites.Placed> candidates = sites.sites().stream()
                .filter(p -> kinds.contains(p.site().kind()) && p.site().builder().v().equals(people))
                .filter(p -> {
                    double r = Math.hypot(p.at().x(), p.at().z());
                    return r >= inner && r <= outer;
                })
                .sorted(SITE_ORDER)
                .toList();
        List<RealmSites.Placed> picked = new ArrayList<>();
        for (RealmSites.Placed p : candidates) {
            if (picked.size() >= limit) break;
            boolean tooClose = picked.stream().anyMatch(q ->
                    Math.hypot(p.at().x() - q.at().x(), p.at().z() - q.at().z()) < DISTINCT);
            if (!tooClose) picked.add(p);
        }
        return List.copyOf(picked);
    }

    /** The people's seat within {@link #NEAR} blocks of a place, the nearest; empty in a world without a history. */
    public static Optional<RealmSites.Placed> near(RealmSites sites, String people, int x, int z) {
        return sites.sites().stream().filter(p -> isSeat(p, people))
                .filter(p -> Math.hypot(p.at().x() - x, p.at().z() - z) <= NEAR)
                .min(Comparator.comparingDouble(p -> Math.hypot(p.at().x() - x, p.at().z() - z)));
    }

    /**
     * The site of one of {@code kinds} its people built nearest a landmark, within {@link #NEAR} blocks: the place the
     * landmark stands for, whose account its book tells (#1634). Empty in a world without a history, and for no kinds.
     */
    public static Optional<RealmSites.Placed> site(RealmSites sites, String people, Set<Site.Kind> kinds, int x, int z) {
        if (kinds.isEmpty()) return Optional.empty();
        return sites.sites().stream().filter(p -> kinds.contains(p.site().kind()) && p.site().builder().v().equals(people))
                .filter(p -> Math.hypot(p.at().x() - x, p.at().z() - z) <= NEAR)
                .min(Comparator.comparingDouble((RealmSites.Placed p) -> Math.hypot(p.at().x() - x, p.at().z() - z))
                        .thenComparingInt(p -> p.site().id().v()));
    }

    private static boolean isSeat(RealmSites.Placed p, String people) {
        Site.Kind k = p.site().kind();
        return (k == Site.Kind.SEAT || k == Site.Kind.ORDER_HOUSE) && p.site().builder().v().equals(people)
                && !p.name().isEmpty();
    }
}
