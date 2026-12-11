package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.realm.trade.TollPost;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToLongFunction;

/**
 * How merchants work the roads (Living world tab, idea 5): how many a road network keeps, where one goes next and
 * what they load, what they pay players and what they ask. They obey the realms' law on the roads (docs/realms.md R3,
 * #1914): they never set out along a road the law shuts, and weigh a road's toll against what the load makes.
 * No Minecraft types.
 */
public final class MerchantRules {
    /** Half a day at each town's square. */
    public static final double STAY_DAYS = 0.5;
    /** A new merchant's purse, in copper. */
    public static final long START_PURSE = 300;
    /** One merchant for every this many links, at least one where any link exists. */
    public static final int LINKS_PER_MERCHANT = 2;
    /**
     * Most merchants on a server (Ian, 2026-12-05: "towns need merchants, traders"). Twelve served a dozen towns; now
     * every settlement is on the road network (realm and high roads), so the cap is set for a world of a hundred-odd
     * towns. A merchant is a record until a player is near, and they don't count against {@link RoadPlanner#MAX_ON_ROAD}.
     */
    public static final int MAX_MERCHANTS = 64;
    /** Most units a merchant carries. */
    public static final int PACK = 48;
    /** Share of a town's price a merchant pays a player for goods it is short of. */
    public static final double BUY_SHARE = 0.8;
    /** Discount per point of goodwill (a trade is one, an escort three), and the most it reaches. */
    public static final double DISCOUNT_PER_REGARD = 0.005;
    public static final double MAX_DISCOUNT = 0.15;
    /** Goodwill for walking a merchant safe into town, and for a trade. */
    public static final int ESCORT_REGARD = 3;
    public static final int TRADE_REGARD = 1;

    private MerchantRules() {
    }

    public static int wanted(int links) {
        if (links <= 0) return 0;
        return Math.min(MAX_MERCHANTS, Math.max(1, Math.round(links / (float) LINKS_PER_MERCHANT)));
    }

    public static double discount(int regard) {
        return Math.min(MAX_DISCOUNT, Math.max(0, regard) * DISCOUNT_PER_REGARD);
    }

    /** The next stop and its load. */
    public record Plan(RoadPlanner.TownView to, RoadPlanner.LinkView link, Map<String, Integer> cargo, long cost) {
    }

    /** The law on goods one way along a road: shut, or open with a toll of a share of the price where they go. */
    public record Way(boolean open, int tollPermille) {
        public static final Way FREE = new Way(true, 0);
        public static final Way SHUT = new Way(false, 0);
    }

    /** The law on the roads as merchants see it: the way from one town to another. */
    @FunctionalInterface
    public interface Law {
        Law FREE = (from, to) -> Way.FREE;

        Way way(UUID from, UUID to);
    }

    /** {@link #next(Merchant, RoadPlanner.TownView, Collection, Collection, Law)} with every road free. */
    public static Optional<Plan> next(Merchant m, RoadPlanner.TownView here, Collection<RoadPlanner.TownView> towns,
                                      Collection<RoadPlanner.LinkView> links) {
        return next(m, here, towns, links, Law.FREE);
    }

    /**
     * Where a merchant at {@code here} goes next: the linked town where the load they can afford makes the most per
     * day of walking after the road's toll, towns they saw lately last. With nothing worth carrying they still move
     * on, to the town they saw longest ago, to see what it has. A road the law shuts is never taken; with every road
     * shut they stay.
     */
    public static Optional<Plan> next(Merchant m, RoadPlanner.TownView here, Collection<RoadPlanner.TownView> towns,
                                      Collection<RoadPlanner.LinkView> links, Law law) {
        return next(m, here, towns, links, law, id -> false);
    }

    /**
     * As {@link #next(Merchant, RoadPlanner.TownView, Collection, Collection, Law)}, but a linked town {@code pulls}
     * accepts (one holding a festival, #1181) comes before every other, however lately seen or poor the load: a merchant
     * detours to a feast. Among several, the usual order picks.
     */
    public static Optional<Plan> next(Merchant m, RoadPlanner.TownView here, Collection<RoadPlanner.TownView> towns,
                                      Collection<RoadPlanner.LinkView> links, Law law, java.util.function.Predicate<UUID> pulls) {
        List<Plan> options = new ArrayList<>();
        Map<UUID, Integer> tolls = new HashMap<>();
        for (RoadPlanner.LinkView link : links) {
            if (!link.a().equals(here.id()) && !link.b().equals(here.id())) continue;
            UUID other = link.other(here.id());
            Way way = law.way(here.id(), other);
            if (!way.open()) continue; // shut by the law: a merchant doesn't smuggle
            tolls.put(other, way.tollPermille());
            towns.stream().filter(t -> t.id().equals(other)).findFirst().ifPresent(to -> {
                Map<String, Integer> cargo = afford(RoadPlanner.cargoFor(here, to, PACK), here.price(), m.purse);
                options.add(new Plan(to, link, cargo, cost(cargo, here.price())));
            });
        }
        if (options.isEmpty()) return Optional.empty();
        ToLongFunction<Plan> gain = p -> profit(p.cargo(), here.price(), p.to().price())
                - toll(p.cargo(), p.to().price(), tolls.getOrDefault(p.to().id(), 0));
        Comparator<Plan> byRecent = Comparator.comparingInt(p -> recency(m, p.to().id()));
        Comparator<Plan> byGain = Comparator.comparingDouble(
                p -> -gain.applyAsLong(p) / RoadPlanner.travelDays(p.link().length(), p.link().kind()));
        Optional<Plan> pulled = options.stream().filter(p -> pulls.test(p.to().id())).min(byRecent.thenComparing(byGain));
        if (pulled.isPresent()) return pulled;
        return options.stream().filter(p -> gain.applyAsLong(p) > 0)
                .min(byRecent.thenComparing(byGain))
                .or(() -> options.stream().min(byRecent.thenComparing(p -> p.to().name())));
    }

    /** The toll a load pays entering a town at {@code permille} of the price it sells for there (whole coppers). */
    public static long toll(Map<String, Integer> cargo, Map<String, Long> price, int permille) {
        return TollPost.due(cargo.entrySet().stream()
                .map(e -> new TollPost.Line(e.getValue(), Math.max(0, price.getOrDefault(e.getKey(), 0L)))).toList(), permille);
    }

    /** 0 for a town never or longest ago seen, rising for the ones seen lately (the latest scores highest). */
    static int recency(Merchant m, UUID town) {
        int i = 0;
        for (UUID t : m.recent) {
            if (t.equals(town)) return Merchant.MEMORY - i;
            i++;
        }
        return 0;
    }

    /** Trims a load to what the purse buys, dearest goods dropped first. */
    static Map<String, Integer> afford(Map<String, Integer> cargo, Map<String, Long> price, long purse) {
        Map<String, Integer> out = new LinkedHashMap<>();
        long left = purse;
        for (Map.Entry<String, Integer> e : cargo.entrySet()) {
            long each = Math.max(1, price.getOrDefault(e.getKey(), 1L));
            int n = (int) Math.min(e.getValue(), left / each);
            if (n > 0) {
                out.put(e.getKey(), n);
                left -= n * each;
            }
        }
        return out;
    }

    public static long cost(Map<String, Integer> cargo, Map<String, Long> price) {
        return cargo.entrySet().stream().mapToLong(e -> e.getValue() * Math.max(1, price.getOrDefault(e.getKey(), 1L))).sum();
    }

    static long profit(Map<String, Integer> cargo, Map<String, Long> buy, Map<String, Long> sell) {
        return cargo.entrySet().stream()
                .mapToLong(e -> e.getValue() * (sell.getOrDefault(e.getKey(), 0L) - buy.getOrDefault(e.getKey(), 0L)))
                .sum();
    }

    /** What a merchant pays a player per unit of a good a town is short of. */
    public static long buyPrice(long townPrice) {
        return Math.max(1, Math.round(townPrice * BUY_SHARE));
    }

    /** Goods a town is short of, worst first: what a merchant standing there will buy from players. */
    public static List<String> wants(RoadPlanner.TownView town, int most) {
        return town.surplus().entrySet().stream().filter(e -> e.getValue() <= -1)
                .sorted(Map.Entry.<String, Double>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .limit(most).map(Map.Entry::getKey).toList();
    }
}
