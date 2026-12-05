package com.cybersicilian.exile.rules.economy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * A day of townsfolk buying from their town's stores with their own coin (docs/economy.md § Purses; Ian, 2026-12-03:
 * "each their own"). Pure: the stores and till are reached through a {@link Till}.
 *
 * <p>Needs go first: every good's needed portions are taken along the demand curve and shared out in proportion when the
 * stores run short. Each pays what they can of it from their purse, and the town covers the rest (alms): nobody freezes
 * for want of a coin, but it costs the town. Wants come after, from what is left: each takes their portion along the
 * curve only as far as their purse reaches, so a good wage buys a drink and an empty purse does not. A day's buy of a
 * good is paid rounded up to the whole copper (garnet bead), so small daily portions are never free. Coins only move
 * from purses into the till.
 *
 * @param <K> whatever names a person (a UUID in Commons)
 */
public final class Households {
    /** A town's stores and till: stock, today's unit price in copper and as a ratio to base, and where coin goes. */
    public interface Till extends Provisioning.Larder {
        /** Today's price of one unit, in copper. */
        long price(String good);

        /** Coin paid into the town's treasury. */
        void pay(long copper);
    }

    /** One person: what they go through, and their purse, which this day spends. */
    public static final class Buyer {
        final Appetite appetite;
        long purse;

        public Buyer(Appetite appetite, long purse) {
            this.appetite = Objects.requireNonNull(appetite);
            this.purse = Math.max(0, purse);
        }

        public long purse() {
            return purse;
        }
    }

    /** The day: the town's take and share met per good, each person's content, coin spent, and needs the town covered. */
    public record Result<K>(Provisioning.Day day, Map<K, Provisioning.Content> content, long spent, long alms) {
    }

    private Households() {
    }

    public static <K> Result<K> day(Map<K, Buyer> buyers, Till till, Predicate<String> counted) {
        Map<K, Map<String, Double>> got = new LinkedHashMap<>();
        buyers.keySet().forEach(k -> got.put(k, new HashMap<>()));
        Map<String, Double> taken = new TreeMap<>(), portion = new TreeMap<>();
        long[] spent = {0}, alms = {0};
        TreeSet<String> goods = new TreeSet<>();
        buyers.values().forEach(b -> goods.addAll(b.appetite.portions().keySet()));
        goods.removeIf(g -> !counted.test(g));
        for (Appetite.Kind kind : Appetite.Kind.values()) { // NEED first, then WANT
            for (String g : goods) {
                double ratio = till.ratio(g);
                long price = Math.max(0, till.price(g));
                Map<K, Double> wanted = new LinkedHashMap<>();
                double total = 0;
                for (var e : buyers.entrySet()) {
                    Appetite.Portion p = e.getValue().appetite.get(g);
                    if (p == null || p.kind() != kind || p.perDay() <= 0) continue;
                    portion.merge(g, p.perDay(), Double::sum);
                    double w = DemandCurve.taken(p, ratio);
                    if (kind == Appetite.Kind.WANT && price > 0) w = Math.min(w, (double) e.getValue().purse / price);
                    wanted.put(e.getKey(), w);
                    total += w;
                }
                if (total <= 0) continue;
                double share = Math.min(1, Math.max(0, till.stock(g)) / total);
                double out = 0;
                for (var e : wanted.entrySet()) {
                    double units = e.getValue() * share;
                    Buyer b = buyers.get(e.getKey());
                    long cost = units > 1e-9 ? (long) Math.ceil(units * price - 1e-9) : 0; // a day's buy, to the garnet
                    long paid = Math.min(cost, b.purse);
                    b.purse -= paid;
                    spent[0] += paid;
                    if (kind == Appetite.Kind.NEED) alms[0] += cost - paid;
                    got.get(e.getKey()).merge(g, units, Double::sum);
                    out += units;
                }
                if (out > 0) till.take(g, out);
                taken.merge(g, out, Double::sum);
            }
        }
        till.pay(spent[0]);
        Map<String, Double> met = new TreeMap<>();
        portion.forEach((g, p) -> met.put(g, Math.min(1, taken.getOrDefault(g, 0.0) / p)));
        Map<K, Provisioning.Content> content = new LinkedHashMap<>();
        buyers.forEach((k, b) -> content.put(k, content(b.appetite, got.get(k), goods)));
        return new Result<>(new Provisioning.Day(taken, met), content, spent[0], alms[0]);
    }

    private static Provisioning.Content content(Appetite a, Map<String, Double> got, java.util.Set<String> counted) {
        List<Double> needs = new ArrayList<>(), wants = new ArrayList<>();
        a.forEach((g, p) -> {
            if (!counted.contains(g) || p.perDay() <= 0) return;
            double m = Math.min(1, got.getOrDefault(g, 0.0) / p.perDay());
            (p.kind() == Appetite.Kind.NEED ? needs : wants).add(m);
        });
        double n = needs.stream().mapToDouble(Double::doubleValue).average().orElse(1);
        double w = wants.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return new Provisioning.Content(n, w, !wants.isEmpty());
    }

    /**
     * Wages owed today paid from a treasury: everyone in full when it can, else each the same share of what is owed.
     * Returns what each was paid; the caller moves the coin.
     */
    public static <K> Map<K, Long> wages(Map<K, Long> owed, long treasury) {
        long total = owed.values().stream().mapToLong(v -> Math.max(0, v)).sum();
        Map<K, Long> paid = new LinkedHashMap<>();
        if (total <= 0) {
            owed.keySet().forEach(k -> paid.put(k, 0L));
            return paid;
        }
        double share = Math.min(1, (double) Math.max(0, treasury) / total);
        owed.forEach((k, v) -> paid.put(k, (long) Math.floor(Math.max(0, v) * share)));
        return paid;
    }
}
