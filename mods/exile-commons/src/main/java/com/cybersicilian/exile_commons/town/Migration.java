package com.cybersicilian.exile_commons.town;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Where an unhappy townsperson goes: the best nearby settlement with a free bedroom and a better life. */
public final class Migration {
    /** Settlements this close (blocks) trade and swap people by road. */
    public static final double ROAD_RANGE = 512;
    /** A Create train line between two stations doubles it. */
    public static final double RAIL_RANGE = 1024;
    /** The destination must be at least this much happier. */
    public static final double MOOD_MARGIN = 10;

    /** Each point of standing between two towns counts as this much mood when a migrant picks where to go. */
    public static final double STANDING_MOOD = 0.5;

    /** How two settlements stand toward each other: Exile Legends' TownTies, raised by aid and lowered by neglect. */
    @FunctionalInterface
    public interface Ties {
        int standing(UUID a, UUID b);
    }

    /** Set by Exile Legends (#901); without it every pair stands at 0. */
    public static volatile Ties ties = (a, b) -> 0;

    /**
     * Who answers for someone the clock would move on as the town's unhappiest: true, and they stay for now (Exile
     * Legends has them say so, and walk out in their own time, #1720).
     */
    @FunctionalInterface
    public interface Clock {
        boolean answers(Settlement town, Townsperson person);
    }

    /** Set by Exile Legends; without it the clock moves anyone. */
    public static volatile Clock clock = (town, person) -> false;

    /**
     * Whether someone answers for a person, asked without asking them anything (the clock's {@link Clock#answers} may
     * have them say they are leaving). The economy's database is told ({@code stays}), and its dawn leaves such a
     * person where they are (#2324). Nothing sets it now: Exile Legends did, for everyone it knows, until Ian's call
     * of 2026-12-13 that the database may move people Legends knows too. It stays for a mod that must hold someone.
     */
    public static volatile java.util.function.BiPredicate<Settlement, Townsperson> known = (town, person) -> false;

    /** A settlement as migration sees it: where it is and how life is there. */
    public record Place(UUID id, double x, double z, double mood, int freeBedrooms) {
    }

    private Migration() {
    }

    public static Optional<Place> destination(Place from, Collection<Place> others, Set<UUID> railLinked) {
        return destination(from, others, railLinked, ties);
    }

    /**
     * The happiest town in reach with a free bedroom and a better life, a friendly town counted happier by its
     * standing ({@link #STANDING_MOOD}): refugees and migrants prefer towns that stood by theirs. Standing picks among
     * the towns that would take them; it never makes a worse town good enough.
     */
    public static Optional<Place> destination(Place from, Collection<Place> others, Set<UUID> railLinked, Ties ties) {
        return destination(from, others, railLinked, ties, place -> 0);
    }

    /** A known offer can rank eligible destinations, but cannot waive the
     * bedroom, range or better-life checks, or change diplomatic standing. */
    public static Optional<Place> destination(Place from, Collection<Place> others, Set<UUID> railLinked, Ties ties,
                                              java.util.function.ToDoubleFunction<Place> preference) {
        return others.stream()
                .filter(p -> !p.id().equals(from.id()))
                .filter(p -> p.freeBedrooms() > 0)
                .filter(p -> p.mood() >= from.mood() + MOOD_MARGIN)
                .filter(p -> distance(from, p) <= (railLinked.contains(p.id()) ? RAIL_RANGE : ROAD_RANGE))
                .max(Comparator.comparingDouble(p -> p.mood() + STANDING_MOOD * ties.standing(from.id(), p.id()) + preference.applyAsDouble(p)));
    }

    public static double distance(Place a, Place b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
}
