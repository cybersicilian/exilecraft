package com.cybersicilian.exile.rules.recipes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What making a list of things takes: each is made the way chosen for it, in whole batches, down to what has no way and
 * must be gathered. What is in store is used first, what a batch makes over is used before another is made, and what is
 * left at the end is spare. Things are ids of any kind (an item, a fluid); amounts are in whatever unit the id counts in.
 * Amounts saturate at {@link Long#MAX_VALUE} rather than wrap, so an absurd goal or a deep chain of large batches reads
 * as "more than can be counted", never as a negative or a small number.
 */
public final class Plan {
    /** One thing a way uses up: any of {@code options} does. */
    public record Part(List<String> options, long amount) {}

    /** A way to make things: what a batch uses up and what it gives. */
    public record Way(String id, List<Part> in, Map<String, Long> out) {}

    public record Goal(String thing, long amount) {}

    /** The way chosen for a thing; null when it is gathered, not made. */
    public interface Ways {
        Way of(String thing);
    }

    /** One line of the plan: {@code need} of a thing, how much was in store, and how many batches of {@code way} make the rest. */
    public record Line(String thing, long need, long stored, Way way, long batches, List<Line> under) {
        /** Wholly in store, or gathered. */
        public boolean leaf() { return under.isEmpty(); }
    }

    /** The plan's lines; what to gather beyond the store, what of the store is used, and what is left over, each by thing. */
    public record Result(List<Line> goals, Map<String, Long> gather, Map<String, Long> used, Map<String, Long> spare, Map<String, Long> batches) {}

    private static final int DEEPEST = 64;

    private final Ways ways;
    private final Map<String, Long> store;
    private final Map<String, Long> gather = new LinkedHashMap<>(), used = new LinkedHashMap<>(), spare = new LinkedHashMap<>(),
            batches = new LinkedHashMap<>();
    /** The things being made above the one in hand: asking for one of them again would go round for ever. */
    private final Set<String> making = new HashSet<>();

    private Plan(Ways ways, Map<String, Long> store) {
        this.ways = ways;
        this.store = new LinkedHashMap<>(store);
    }

    /** Missing input units for one batch. Each unit of stock can cover only one input.
     * Reject routes that cannot make the requested product or require it to start. */
    public static long shortfall(String product, Way route, Map<String, Long> stock) {
        if (route.out().getOrDefault(product, 0L) <= 0) return Long.MAX_VALUE;
        Map<String, Long> used = new LinkedHashMap<>();
        long total = 0;
        for (Part part : route.in()) {
            long left = part.amount();
            boolean possible = false;
            for (String option : part.options()) {
                if (product.equals(option)) continue;
                possible = true;
                long count = stock.getOrDefault(option, 0L) - used.getOrDefault(option, 0L);
                if (count <= 0) continue;
                long taken = Math.min(left, count);
                used.merge(option, taken, Long::sum);
                left -= taken;
                if (left == 0) break;
            }
            if (!possible || Long.MAX_VALUE - total <= left) return Long.MAX_VALUE;
            total += left;
        }
        return total;
    }

    public static Result work(List<Goal> goals, Ways ways, Map<String, Long> store) {
        Plan plan = new Plan(ways, store);
        List<Line> lines = new ArrayList<>();
        for (Goal g : goals) if (g.amount() > 0) lines.add(plan.line(g.thing(), g.amount()));
        plan.spare.values().removeIf(n -> n == 0);
        return new Result(lines, plan.gather, plan.used, plan.spare, plan.batches);
    }

    private Line line(String thing, long need) {
        long over = take(spare, thing, need);
        long stored = take(store, thing, need - over);
        if (stored > 0) used.merge(thing, stored, Plan::plus);
        long left = need - over - stored;
        if (left == 0) return new Line(thing, need, stored, null, 0, List.of());
        Way way = making.contains(thing) || making.size() >= DEEPEST ? null : ways.of(thing);
        long each = way == null ? 0 : way.out().getOrDefault(thing, 0L);
        if (each <= 0) {
            gather.merge(thing, left, Plan::plus);
            return new Line(thing, need, stored, null, 0, List.of());
        }
        long n = left / each + (left % each == 0 ? 0 : 1);
        making.add(thing);
        List<Line> under = new ArrayList<>();
        for (Part p : way.in()) if (p.amount() > 0 && !p.options().isEmpty()) under.add(line(choose(p, n), times(p.amount(), n)));
        making.remove(thing);
        batches.merge(way.id(), n, Plan::plus);
        way.out().forEach((out, amount) -> {
            if (amount == null || amount <= 0) return;
            long extra = times(amount, n) - (out.equals(thing) ? left : 0);
            if (extra > 0) spare.merge(out, extra, Plan::plus);
        });
        return new Line(thing, need, stored, way, n, under);
    }

    /** The option there is most of when there is enough of it, else one that can be made, else the first. */
    private String choose(Part p, long batches) {
        long need = times(p.amount(), batches);
        String best = null;
        long most = need - 1;
        for (String o : p.options()) {
            long have = plus(spare.getOrDefault(o, 0L), store.getOrDefault(o, 0L));
            if (have > most) {
                most = have;
                best = o;
            }
        }
        if (best != null) return best;
        for (String o : p.options()) if (!making.contains(o) && ways.of(o) != null) return o;
        return p.options().get(0);
    }

    /** a + b for counts, held at {@link Long#MAX_VALUE}; negatives count as none. */
    static long plus(long a, long b) {
        a = Math.max(0, a);
        b = Math.max(0, b);
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    /** a × b for counts, held at {@link Long#MAX_VALUE}; negatives count as none. */
    static long times(long a, long b) {
        if (a <= 0 || b <= 0) return 0;
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    private static long take(Map<String, Long> from, String thing, long want) {
        long have = from.getOrDefault(thing, 0L), n = Math.max(0, Math.min(have, want));
        if (n > 0) from.put(thing, have - n);
        return n;
    }
}
