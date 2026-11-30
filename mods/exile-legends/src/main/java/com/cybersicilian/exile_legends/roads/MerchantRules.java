package com.cybersicilian.exile_legends.roads;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * How merchants work the roads (Living world tab, idea 5): how many a road network keeps, where one goes next and
 * what they load, what they pay players and what they ask. No Minecraft types.
 */
public final class MerchantRules {
    /** Half a day at each town's square. */
    public static final double STAY_DAYS = 0.5;
    /** A new merchant's purse, in copper. */
    public static final long START_PURSE = 300;
    /** One merchant for every this many links, at least one where any link exists. */
    public static final int LINKS_PER_MERCHANT = 2;
    public static final int MAX_MERCHANTS = 12;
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

    /**
     * Where a merchant at {@code here} goes next: the linked town where the load they can afford makes the most per
     * day of walking, towns they saw lately last. With nothing worth carrying they still move on, to the town they
     * saw longest ago, to see what it has.
     */
    public static Optional<Plan> next(Merchant m, RoadPlanner.TownView here, Collection<RoadPlanner.TownView> towns,
                                      Collection<RoadPlanner.LinkView> links) {
        List<Plan> options = new ArrayList<>();
        for (RoadPlanner.LinkView link : links) {
            if (!link.a().equals(here.id()) && !link.b().equals(here.id())) continue;
            UUID other = link.other(here.id());
            towns.stream().filter(t -> t.id().equals(other)).findFirst().ifPresent(to -> {
                Map<String, Integer> cargo = afford(RoadPlanner.cargoFor(here, to, PACK), here.price(), m.purse);
                options.add(new Plan(to, link, cargo, cost(cargo, here.price())));
            });
        }
        if (options.isEmpty()) return Optional.empty();
        Comparator<Plan> byRecent = Comparator.comparingInt(p -> recency(m, p.to().id()));
        Comparator<Plan> byGain = Comparator.comparingDouble(
                p -> -profit(p.cargo(), here.price(), p.to().price()) / RoadPlanner.travelDays(p.link().length(), p.link().kind()));
        return options.stream().filter(p -> profit(p.cargo(), here.price(), p.to().price()) > 0)
                .min(byRecent.thenComparing(byGain))
                .or(() -> options.stream().min(byRecent.thenComparing(p -> p.to().name())));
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
