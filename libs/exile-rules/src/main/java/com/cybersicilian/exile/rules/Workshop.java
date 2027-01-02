package com.cybersicilian.exile.rules;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * A built workshop (docs/workshops.md): the pack's Cooking-for-Blockheads rule for every craft. Appliances, counters
 * and storage that touch a workshop's table, or touch one that does, or stand in the same room, join into one
 * workshop, which the table reads as a whole. A recipe lists the appliance kinds it needs; a workshop missing one cannot make it, and a workshop with more
 * kinds works faster. A batch uses the appliances directly. Skill improves throughput.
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
    public enum Verdict { OK, MISSING_APPLIANCE }

    private Workshop() {}

    /**
     * Joins every appliance that touches the table or another joined appliance (faces, edges and corners), up to
     * {@code maxBlocks}. {@code kindsAt} gives a position's appliance kinds, or null or empty when it is not one.
     */
    public static Layout scan(Pos table, Function<Pos, Set<String>> kindsAt, int maxBlocks) {
        return scan(table, List.of(), kindsAt, maxBlocks);
    }

    /**
     * As {@link #scan(Pos, Function, int)}, with {@code sameRoom} joined too: the blocks of the table's room (the
     * caller finds them), each joining when it is an appliance and bringing in whatever touches it. The table comes
     * first, so its own chain is never crowded out by the room.
     */
    public static Layout scan(Pos table, Collection<Pos> sameRoom, Function<Pos, Set<String>> kindsAt, int maxBlocks) {
        Map<Pos, Set<String>> found = new LinkedHashMap<>();
        Set<Pos> seen = new HashSet<>();
        Deque<Pos> queue = new ArrayDeque<>();
        queue.add(table);
        seen.add(table);
        for (Pos p : sameRoom) if (seen.add(p)) queue.add(p);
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

    /** The panel, rack, hired hand and player all ask the same question about the room. */
    public static Verdict check(Layout workshop, Collection<String> needs) {
        return workshop.kinds().containsAll(needs) ? Verdict.OK : Verdict.MISSING_APPLIANCE;
    }

    /** Appliance recipes historically call their complexity "ring". They have no physical grid.
     * A trained operator saves up to 20% on simple batches and 40% on the most involved ones.
     * Hauling time, external machines and actual crafting-grid sizes are independent. */
    public static double workFactor(int complexity, int level) {
        double saving = .20 + .04 * Math.clamp(complexity - 3, 0, 5);
        return 1.0 - FlatBonus.at(saving,level);
    }

    /** The kinds a recipe needs that the workshop lacks. */
    public static Set<String> missing(Layout workshop, Collection<String> needs) {
        Set<String> out = new HashSet<>();
        for (String n : needs) if (!workshop.has(n)) out.add(n);
        return out;
    }

    /**
     * How long the table takes: each appliance kind past the first cuts the time by {@code speedPerKind}, down to
     * {@code minFactor}. World conditions ({@link #CONDITION} kinds) are not appliances and don't count.
     */
    public static double workSeconds(double baseSeconds, Layout workshop, double speedPerKind, double minFactor) {
        long kinds = workshop.kinds().stream().filter(k -> !k.startsWith(CONDITION)).count();
        int extra = (int) Math.max(0, kinds - 1);
        return baseSeconds * Math.max(minFactor, 1.0 - speedPerKind * extra);
    }

    // ---- The world as conditions (docs/workshops-in-the-world.md, #1159) -------------------------------------

    /** A kind that names something about an appliance's place, not an appliance: {@code @water}, {@code @heat/hot}. */
    public static final String CONDITION = "@";

    /**
     * What a world condition does for a recipe: when an appliance of kind {@code on} that the recipe needs also has
     * {@code condition} (a tub touching water, a fire at the hot rung), the time is multiplied by {@code time}; when
     * {@code on} is null the condition anywhere in the workshop does it. {@code smoke} multiplies a recipe's smoke the
     * same way (a chimney). Boosts only ever help (factors at most 1), so no recipe needs one: the progression guard.
     */
    public record Boost(String condition, String on, double time, double smoke) {
        public Boost {
            if (time <= 0 || time > 1 || smoke < 0 || smoke > 1) throw new IllegalArgumentException("a boost only helps: " + condition);
        }
    }

    static boolean met(Layout workshop, Collection<String> needs, Boost b) {
        if (b.on() == null) return workshop.has(b.condition());
        if (!needs.contains(b.on())) return false;
        for (Set<String> k : workshop.blocks().values()) if (k.contains(b.on()) && k.contains(b.condition())) return true;
        return false;
    }

    /** The time factor the world gives a recipe needing {@code needs}: the product of every boost that is met. */
    public static double timeFactor(Layout workshop, Collection<String> needs, List<Boost> boosts) {
        double f = 1;
        for (Boost b : boosts) if (met(workshop, needs, b)) f *= b.time();
        return f;
    }

    /** The smoke factor, the same way. */
    public static double smokeFactor(Layout workshop, Collection<String> needs, List<Boost> boosts) {
        double f = 1;
        for (Boost b : boosts) if (met(workshop, needs, b)) f *= b.smoke();
        return f;
    }

    // ---- Strokes (docs/workshops-in-the-world.md, #1158) ------------------------------------------------------

    /**
     * Ticks left after one stroke of hand work on a batch with {@code ticksLeft} to go: a stroke takes off
     * {@code share} of the batch's whole time (a tool strikes harder), never below zero. A batch left alone still
     * finishes on its own, so a stroke only ever speeds it.
     */
    public static int afterStroke(int ticksLeft, int ticksTotal, double share) {
        return Math.max(0, ticksLeft - (int) Math.ceil(ticksTotal * share));
    }
}
