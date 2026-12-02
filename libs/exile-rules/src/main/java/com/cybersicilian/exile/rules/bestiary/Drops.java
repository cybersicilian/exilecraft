package com.cybersicilian.exile.rules.bestiary;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Reads what a creature drops out of its loot table's JSON, for the bestiary's drops line: each item once, how many, and
 * how likely on one kill. Counts weights, rolls and plain chances; a condition it does not know (killed by a player, on
 * fire, a looting level) is taken as met, so a chance shown is the best case without looting.
 */
public final class Drops {
    /** Nested tables followed, so a table that names itself ends. */
    private static final int DEPTH = 4;

    /** One item, {@code min} to {@code max} at a time, {@code chance} (0 to 1) that a kill yields any. */
    public record Drop(String item, int min, int max, double chance) {}

    private Drops() {}

    /**
     * @param json   the loot table
     * @param tables a nested table's id to its JSON, "" when unknown
     * @throws IllegalArgumentException when the text is not JSON
     */
    public static List<Drop> read(String json, UnaryOperator<String> tables) {
        Map<String, Drop> out = new LinkedHashMap<>();
        table(Json.parse(json), 1, tables, DEPTH, out);
        return List.copyOf(out.values());
    }

    private static void table(Object root, double chance, UnaryOperator<String> tables, int depth, Map<String, Drop> out) {
        if (!(root instanceof Map<?, ?> t) || depth <= 0) return;
        for (Object p : list(t.get("pools"))) {
            if (!(p instanceof Map<?, ?> pool)) continue;
            double rolls = Math.max(0, range(pool.get("rolls"), 1)[1]);
            double met = chance * conditions(pool);
            List<?> entries = list(pool.get("entries"));
            double weights = 0;
            for (Object e : entries) weights += weight(e);
            for (Object e : entries) {
                double once = weights <= 0 ? 0 : weight(e) / weights;
                entry(e, met, once, rolls, pool, tables, depth, out);
            }
        }
    }

    /** One entry, taken with chance {@code once} on each of {@code rolls} rolls of a pool that rolls with chance {@code met}. */
    private static void entry(Object e, double met, double once, double rolls, Map<?, ?> pool, UnaryOperator<String> tables,
                              int depth, Map<String, Drop> out) {
        if (!(e instanceof Map<?, ?> entry)) return;
        double p = once * conditions(entry);
        double any = met * (p >= 1 ? 1 : 1 - Math.pow(1 - p, rolls));
        String type = String.valueOf(entry.get("type"));
        type = type.substring(type.indexOf(':') + 1);
        switch (type) {
            case "item" -> {
                int[] n = count(entry, count(pool, new int[] {1, 1}));
                if (n[1] > 0) add(out, new Drop(String.valueOf(entry.get("name")), n[0], n[1], any));
            }
            case "loot_table" -> {
                Object v = entry.get("value");
                if (v instanceof String id) {
                    String json = tables.apply(id);
                    if (!json.isEmpty()) table(Json.parse(json), any, tables, depth - 1, out);
                } else {
                    table(v, any, tables, depth - 1, out);
                }
            }
            case "alternatives", "group", "sequence" -> {
                for (Object child : list(entry.get("children"))) entry(child, met, p, rolls, pool, tables, depth, out);
            }
            default -> { }
        }
    }

    /** Keeps each item once, at its likeliest. */
    private static void add(Map<String, Drop> out, Drop d) {
        if (d.chance() <= 0) return;
        out.merge(d.item(), d, (a, b) -> new Drop(a.item(), Math.min(a.min(), b.min()), Math.max(a.max(), b.max()),
                Math.max(a.chance(), b.chance())));
    }

    private static double weight(Object e) { return e instanceof Map<?, ?> m && m.get("weight") instanceof Double d ? d : 1; }

    private static double conditions(Map<?, ?> of) {
        double p = 1;
        for (Object o : list(of.get("conditions"))) {
            if (!(o instanceof Map<?, ?> c)) continue;
            String id = String.valueOf(c.get("condition"));
            if (id.endsWith(":random_chance")) p *= range(c.get("chance"), 1)[1];
            else if (id.endsWith(":random_chance_with_enchanted_bonus")) p *= range(c.get("unenchanted_chance"), 1)[1];
        }
        return Math.max(0, Math.min(1, p));
    }

    /** The count its {@code set_count} functions give, over {@code from}. */
    private static int[] count(Map<?, ?> of, int[] from) {
        int[] n = from;
        for (Object o : list(of.get("functions"))) {
            if (!(o instanceof Map<?, ?> f) || !String.valueOf(f.get("function")).endsWith(":set_count")) continue;
            double[] r = range(f.get("count"), 1);
            int lo = (int) Math.max(0, Math.round(r[0])), hi = (int) Math.max(0, Math.round(r[1]));
            n = Boolean.TRUE.equals(f.get("add")) ? new int[] {n[0] + lo, n[1] + hi} : new int[] {lo, hi};
        }
        return n;
    }

    /** A number provider as its least and most: a number, {@code {min, max}}, {@code {value}} or {@code {n, p}}. */
    private static double[] range(Object v, double fallback) {
        if (v instanceof Double d) return new double[] {d, d};
        if (v instanceof Map<?, ?> m) {
            if (m.containsKey("value")) return range(m.get("value"), fallback);
            if (m.containsKey("max")) return new double[] {range(m.get("min"), 0)[0], range(m.get("max"), fallback)[1]};
            if (m.containsKey("n")) return new double[] {0, range(m.get("n"), fallback)[1]};
        }
        return new double[] {fallback, fallback};
    }

    private static List<?> list(Object v) { return v instanceof List<?> l ? l : new ArrayList<>(); }
}
