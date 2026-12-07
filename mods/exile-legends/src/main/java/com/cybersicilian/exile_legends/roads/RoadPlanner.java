package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Migration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Who sets out on the roads today (Living world tab, idea 5). The world glue turns Commons' settlements and links
 * into {@link TownView}s and {@link LinkView}s once a day; this decides departures. No Minecraft types.
 *
 * <ul>
 *   <li><b>Merchants</b> are not planned here: they are lasting people who run circuits ({@link MerchantRules}),
 *       using {@link #cargoFor} to choose their loads.</li>
 *   <li><b>Refugees</b> leave a town whose mood has fallen badly, for a linked town with room.</li>
 *   <li><b>Pilgrims</b> walk from a town to a place the Chronicle remembers, and pay a guide.</li>
 * </ul>
 */
public final class RoadPlanner {
    /** A town below this mood sends refugees. */
    public static final double REFUGEE_MOOD = 25;
    public static final double REFUGEE_CHANCE = 0.3;
    /** Days between refugee groups from one town. */
    public static final int REFUGEE_COOLDOWN_DAYS = 5;
    public static final int MAX_REFUGEES = 4;
    public static final double PILGRIM_CHANCE = 0.05;
    public static final int PILGRIM_MIN_POPULATION = 6;
    /** Farthest landmark a pilgrim sets out for, in blocks. */
    public static final double PILGRIM_RANGE = 1500;
    /** Pilgrims walk slowly, off the roads. */
    public static final double PILGRIM_BLOCKS_PER_DAY = 200;
    /** Copper a pilgrim group pays a guide per 100 blocks of the walk. */
    public static final long GUIDE_FEE_PER_100 = 6;
    /**
     * Most refugees and pilgrims on the roads of a server at once (keeps the save and the spawn checks small);
     * merchants have their own cap ({@link MerchantRules#MAX_MERCHANTS}).
     */
    public static final int MAX_ON_ROAD = 48;

    /** A town as the roads see it. {@code surplus} is stock minus target per commodity (negative: short). */
    public record TownView(UUID id, String name, String dimension, double x, double z, int population, double mood,
                           int freeBedrooms, Map<String, Double> surplus, Map<String, Long> price, long treasury) {
    }

    /** A link between two towns; {@code kind} is a Commons transport kind id ("trail", "road", ...). */
    public record LinkView(UUID a, UUID b, double length, String kind, double cargoPerDay) {
        public boolean joins(UUID x, UUID y) {
            return (a.equals(x) && b.equals(y)) || (a.equals(y) && b.equals(x));
        }

        public UUID other(UUID x) {
            return a.equals(x) ? b : a;
        }
    }

    /** A place the Chronicle remembers that pilgrims walk to. */
    public record Landmark(long entryId, String name, String dimension, double x, double z) {
    }

    private RoadPlanner() {
    }

    /** Blocks a day for a kind of link; better roads are faster. */
    public static double blocksPerDay(String kind) {
        return switch (kind == null ? "" : kind) {
            case "road" -> 400;
            case "river" -> 600;
            case "train" -> 3000;
            default -> 240; // trail
        };
    }

    public static double travelDays(double length, String kind) {
        return Math.max(0.25, length / blocksPerDay(kind));
    }

    /**
     * What a peddler loads at {@code from} for {@code to}: goods {@code from} has beyond its target, that {@code to}
     * is short of and pays at least as much for, best margin first, up to {@code capacity} units.
     */
    public static Map<String, Integer> cargoFor(TownView from, TownView to, int capacity) {
        Map<String, Integer> out = new LinkedHashMap<>();
        List<String> goods = new ArrayList<>();
        for (Map.Entry<String, Double> e : from.surplus().entrySet()) {
            String c = e.getKey();
            if (e.getValue() < 1) continue;
            if (to.surplus().getOrDefault(c, 0.0) >= 0) continue;
            if (to.price().getOrDefault(c, 0L) < from.price().getOrDefault(c, Long.MAX_VALUE)) continue;
            goods.add(c);
        }
        goods.sort(Comparator.comparingLong((String c) -> to.price().getOrDefault(c, 0L) - from.price().getOrDefault(c, 0L))
                .reversed().thenComparing(c -> c));
        int left = capacity;
        for (String c : goods) {
            if (left <= 0) break;
            int spare = (int) Math.floor(from.surplus().get(c));
            int want = (int) Math.ceil(-to.surplus().getOrDefault(c, 0.0));
            int n = Math.min(left, Math.min(spare, want));
            if (n > 0) {
                out.put(c, n);
                left -= n;
            }
        }
        return out;
    }

    /**
     * The day's departures. {@code onRoad} is every refugee and pilgrim already travelling; {@code lastRefugees} is
     * town to day.
     */
    public static List<Traveler> plan(long day, Collection<TownView> towns, Collection<LinkView> links,
                                      Collection<Landmark> landmarks, Collection<Traveler> onRoad,
                                      Map<UUID, Long> lastRefugees, Random rng) {
        List<Traveler> out = new ArrayList<>();
        Map<UUID, TownView> byId = new LinkedHashMap<>();
        towns.forEach(t -> byId.put(t.id(), t));
        int room = MAX_ON_ROAD - onRoad.size();
        for (TownView t : towns) {
            if (room - out.size() <= 0) break;
            refugees(day, t, linkedTo(t, links, byId), lastRefugees, rng).ifPresent(out::add);
        }
        for (TownView t : towns) {
            if (room - out.size() <= 0) break;
            pilgrim(day, t, landmarks, rng).ifPresent(out::add);
        }
        return out;
    }

    /** Linked towns of {@code t}, nearest first. */
    static List<TownView> linkedTo(TownView t, Collection<LinkView> links, Map<UUID, TownView> byId) {
        List<TownView> out = new ArrayList<>();
        for (LinkView l : links) {
            if (l.a().equals(t.id()) || l.b().equals(t.id())) {
                TownView o = byId.get(l.other(t.id()));
                if (o != null) out.add(o);
            }
        }
        out.sort(Comparator.comparingDouble(o -> Math.hypot(o.x() - t.x(), o.z() - t.z())));
        return out;
    }

    /** True when a town's mood has fallen far enough that some of its people take to the road. */
    public static boolean desperate(TownView t) {
        return t.population() >= 2 && t.mood() < REFUGEE_MOOD;
    }

    public static int refugeeGroup(int population) {
        return Math.max(1, Math.min(MAX_REFUGEES, population / 4));
    }

    static Optional<Traveler> refugees(long day, TownView from, List<TownView> linked, Map<UUID, Long> lastRefugees,
                                       Random rng) {
        if (!desperate(from)) return Optional.empty();
        Long last = lastRefugees.get(from.id());
        if (last != null && day - last < REFUGEE_COOLDOWN_DAYS) return Optional.empty();
        if (rng.nextDouble() >= REFUGEE_CHANCE) return Optional.empty();
        int group = refugeeGroup(from.population());
        Optional<TownView> dest = linked.stream().filter(o -> o.freeBedrooms() > 0).findFirst();
        if (dest.isEmpty()) return Optional.empty();
        TownView to = dest.get();
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.REFUGEE, from.id(), to.id(), from.name(), to.name(),
                from.dimension(), from.x(), from.z(), to.x(), to.z(), day + rng.nextDouble() * 0.25,
                travelDays(Math.hypot(to.x() - from.x(), to.z() - from.z()), "trail"));
        t.people = Math.min(group, to.freeBedrooms());
        lastRefugees.put(from.id(), day);
        return Optional.of(t);
    }

    /**
     * Where someone who walks out goes (#1720): the linked town with a bed they would like best, by its mood and how
     * the two towns stand ({@link Migration#STANDING_MOOD}); with none, a rival's, a town in road range with a bed
     * that stands ill with theirs. Empty: nowhere to go.
     */
    public static Optional<Migration.Place> walkOutTo(Migration.Place from, Collection<Migration.Place> towns, Set<UUID> linked,
                                                      Migration.Ties ties) {
        List<Migration.Place> room = towns.stream().filter(t -> !t.id().equals(from.id()) && t.freeBedrooms() > 0).toList();
        Comparator<Migration.Place> liked = Comparator.<Migration.Place>comparingDouble(t -> t.mood()
                + Migration.STANDING_MOOD * ties.standing(from.id(), t.id())).thenComparing(Migration.Place::id);
        return room.stream().filter(t -> linked.contains(t.id())).max(liked)
                .or(() -> room.stream().filter(t -> ties.standing(from.id(), t.id()) < 0
                        && Migration.distance(from, t) <= Migration.ROAD_RANGE).max(liked));
    }

    static Optional<Traveler> pilgrim(long day, TownView from, Collection<Landmark> landmarks, Random rng) {
        if (from.population() < PILGRIM_MIN_POPULATION || rng.nextDouble() >= PILGRIM_CHANCE) return Optional.empty();
        List<Landmark> near = landmarks.stream()
                .filter(l -> l.dimension().equals(from.dimension()))
                .filter(l -> {
                    double d = Math.hypot(l.x() - from.x(), l.z() - from.z());
                    return d > 64 && d <= PILGRIM_RANGE;
                })
                .toList();
        if (near.isEmpty()) return Optional.empty();
        Landmark l = near.get(rng.nextInt(near.size()));
        double length = Math.hypot(l.x() - from.x(), l.z() - from.z());
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PILGRIM, from.id(), null, from.name(), l.name(),
                from.dimension(), from.x(), from.z(), l.x(), l.z(), day + rng.nextDouble() * 0.25,
                Math.max(0.25, length / PILGRIM_BLOCKS_PER_DAY));
        t.people = 1 + rng.nextInt(3);
        t.purse = guideFee(length);
        t.landmarkEntry = l.entryId();
        return Optional.of(t);
    }

    public static long guideFee(double length) {
        return Math.max(5, Math.round(length / 100.0 * GUIDE_FEE_PER_100));
    }
}
