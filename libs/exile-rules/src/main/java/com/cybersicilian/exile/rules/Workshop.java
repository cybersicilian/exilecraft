package com.cybersicilian.exile.rules;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * A built workshop (docs/workshops.md): the pack's Cooking-for-Blockheads rule for every craft. Appliances, counters
 * and storage that touch a workshop's table, or touch one that does, join into one workshop, which the table reads as a
 * whole. A recipe lists the appliance kinds it needs; a workshop missing one cannot make it, and a workshop with more
 * kinds works faster. Bigger recipes need a bigger grid ring, which comes with the workshop's skill.
 *
 * <p>The kitchen ({@link Kitchen}) is one workshop; the Chemist's lab, the Arcana study, the smithy, the carpenter's
 * shop and the textile room are others. Nothing here knows which.
 */
public final class Workshop {
    /** What a flood fill from the table found: each joined block's appliance kinds, and their union. */
    public record Layout(Map<Pos, Set<String>> blocks, Set<String> kinds) {
        public int size() { return blocks.size(); }

        public boolean has(String kind) { return kinds.contains(kind); }
    }

    /** Why the table can or cannot make a recipe. */
    public enum Verdict { OK, MISSING_APPLIANCE, RING_TOO_SMALL }

    private Workshop() {}

    /**
     * Joins every appliance that touches the table or another joined appliance (faces, edges and corners), up to
     * {@code maxBlocks}. {@code kindsAt} gives a position's appliance kinds, or null or empty when it is not one.
     */
    public static Layout scan(Pos table, Function<Pos, Set<String>> kindsAt, int maxBlocks) {
        Map<Pos, Set<String>> found = new LinkedHashMap<>();
        Set<Pos> seen = new HashSet<>();
        Deque<Pos> queue = new ArrayDeque<>();
        queue.add(table);
        seen.add(table);
        Set<String> all = new HashSet<>();
        while (!queue.isEmpty() && found.size() < maxBlocks) {
            Pos p = queue.poll();
            if (!p.equals(table)) {
                Set<String> k = kindsAt.apply(p);
                if (k == null || k.isEmpty()) continue;
                found.put(p, k);
                all.addAll(k);
            }
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Pos n = p.offset(dx, dy, dz);
                        if (seen.add(n)) queue.add(n);
                    }
        }
        return new Layout(Collections.unmodifiableMap(found), Collections.unmodifiableSet(all));
    }

    /** Whether the table can make a recipe needing {@code needs} at grid ring {@code ring}, for a worker whose ring cap is {@code ringCap}. */
    public static Verdict check(Layout workshop, Collection<String> needs, int ring, int ringCap) {
        for (String n : needs) if (!workshop.has(n)) return Verdict.MISSING_APPLIANCE;
        if (ring > ringCap) return Verdict.RING_TOO_SMALL;
        return Verdict.OK;
    }

    /** The kinds a recipe needs that the workshop lacks. */
    public static Set<String> missing(Layout workshop, Collection<String> needs) {
        Set<String> out = new HashSet<>();
        for (String n : needs) if (!workshop.has(n)) out.add(n);
        return out;
    }

    /** How long the table takes: each appliance kind past the first cuts the time by {@code speedPerKind}, down to {@code minFactor}. */
    public static double workSeconds(double baseSeconds, Layout workshop, double speedPerKind, double minFactor) {
        int extra = Math.max(0, workshop.kinds().size() - 1);
        return baseSeconds * Math.max(minFactor, 1.0 - speedPerKind * extra);
    }
}
