package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.TownWants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure production-chain readout for a settlement (docs/plans/command-post-rts.md phase 6, #753): for each relevant
 * good, how much the town makes per day, how much its people and workshops use per day, what sits in stock, how many
 * active makers work it, and—when the town is short—which profession makes it (preferring a trade with an open
 * workplace seat). No Minecraft types, so unit-tested in JUnit.
 */
public final class ChainReadout {
    private static final double EPS = 1e-6;

    /** One row of the goods table on the Command Post's town page. */
    public record Row(String good, double made, double used, double stock, int makers, String openTrade) {
        public double net() { return made - used; }

        public boolean surplus() { return net() > EPS; }

        public boolean deficit() { return net() < -EPS; }
    }

    private ChainReadout() {}

    /** Computes the settlement's goods chain rows, deficits first, then active goods, then alphabetical. */
    public static List<Row> of(Settlement s, CommodityRegistry goods, Map<String, Profession> professions) {
        Map<String, Double> made = new HashMap<>();
        Map<String, Double> used = new HashMap<>();
        Map<String, Integer> makers = new HashMap<>();
        Map<String, Integer> seatsTaken = new HashMap<>();

        for (Townsperson p : s.people) {
            if (p.profession == null || p.isChild(s.day) || p.employed() || Absences.away(s, p)) continue;
            Profession job = professions.get(p.profession);
            if (job == null) continue;
            seatsTaken.merge(job.id(), 1, Integer::sum);

            Map.Entry<String, Double> today = s.today(goods, job);
            double raw = job.output() * Profession.levelFactor(p.level(job.skill()))
                    * Mood.outputFactor(p.needs.mood())
                    * RoomVerbs.yieldFactor(s, p.profession);
            double output = raw * today.getValue();
            made.merge(today.getKey(), output, Double::sum);
            makers.merge(today.getKey(), 1, Integer::sum);
            for (Map.Entry<String, Double> in : job.inputs().entrySet()) {
                if (in.getValue() > 0) used.merge(in.getKey(), raw * in.getValue(), Double::sum);
            }
        }

        // Townspeople consumption (food, fuel, clothes, tools, wants).
        for (Commodity c : goods.all()) {
            double perDay = TownWants.perDay(s, c);
            if (perDay > 0) used.merge(c.id(), perDay, Double::sum);
        }

        Set<String> ids = new LinkedHashSet<>();
        for (Commodity c : goods.all()) {
            String id = c.id();
            double m = made.getOrDefault(id, 0.0);
            double u = used.getOrDefault(id, 0.0);
            double st = s.market.stock(id);
            if (m > EPS || u > EPS || st > EPS || c.minTier().ordinal() <= s.tier.ordinal()) {
                ids.add(id);
            }
        }
        ids.addAll(made.keySet());
        ids.addAll(used.keySet());

        List<Row> rows = new ArrayList<>(ids.size());
        for (String id : ids) {
            double m = made.getOrDefault(id, 0.0);
            double u = used.getOrDefault(id, 0.0);
            double st = s.market.stock(id);
            int mk = makers.getOrDefault(id, 0);
            double target = goods.get(id).map(c -> TownWants.target(s, c)).orElse(0.0);
            boolean shortGood = m + EPS < u || (u > EPS && st < target && mk == 0);
            String openTrade = shortGood ? openTradeFor(s, id, professions, seatsTaken) : "";
            rows.add(new Row(id, m, u, st, mk, openTrade));
        }

        rows.sort(Comparator.comparingInt((Row r) -> r.deficit() ? 0 : (r.made() > EPS || r.used() > EPS || r.stock() > EPS) ? 1 : 2)
                .thenComparingDouble(Row::net)
                .thenComparing(Row::good));
        return List.copyOf(rows);
    }

    /** Picks the profession that produces {@code good}, preferring one with a free workplace seat in town. */
    private static String openTradeFor(Settlement s, String good, Map<String, Profession> professions,
                                       Map<String, Integer> seatsTaken) {
        String fallback = "";
        List<Profession> matching = professions.values().stream()
                .filter(p -> good.equals(p.product()))
                .sorted(Comparator.comparing(Profession::id))
                .toList();
        for (Profession p : matching) {
            if (fallback.isEmpty()) fallback = p.id();
            int capacity = s.rooms.getOrDefault(p.workRoom(), 0) * Settlement.WORKERS_PER_ROOM;
            if (seatsTaken.getOrDefault(p.id(), 0) < capacity) return p.id();
        }
        return fallback;
    }
}
