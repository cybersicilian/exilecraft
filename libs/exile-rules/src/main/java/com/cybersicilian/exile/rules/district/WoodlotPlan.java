package com.cybersicilian.exile.rules.district;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which trees a woodlot's woodcutters fell (docs/plans/districts.md § 6, D2, #2444). Only grown trees come down; young
 * ones stand. Of every full eight trees of a species (young ones counted) the biggest grown one stays as the seed
 * tree. Giant trees wait for a woodcutter of trade level {@link #GIANT_LEVEL}. Nearest first.
 */
public final class WoodlotPlan {
    /** One planting to finish after a cut, even if the seed drops after the cutter goes home. */
    public record Plant(long stump, String species, boolean living) {
        public static final int LIMIT = 128;
        public boolean valid() { return !species.isBlank() && species.length() <= 255; }
    }

    /** Only logs already inspected on a grown tree may be resumed after its crown is gone. */
    public record Cut(long stump, String species, List<Long> logs) {
        public static final int MAX_LOGS = 256;
        public Cut {
            logs = List.copyOf(logs);
        }
        public boolean valid() {
            return !species.isBlank() && species.length() <= 255 && !logs.isEmpty() && logs.size() <= MAX_LOGS;
        }
    }

    public static final int MIN_LOGS = 4;
    /** One seed tree stands for every this many trees of a species. */
    public static final int SEED_EVERY = 8;
    /** More logs than this is a giant tree; and the trade level that fells one. */
    public static final int GIANT_LOGS = 48, GIANT_LEVEL = 3;

    private WoodlotPlan() {}

    /** A tree standing in the woodlot: its stump, its species (the log's id) and its logs; young when not yet grown. */
    public record Tree(int x, int y, int z, String species, int logs) {
        public boolean grown() { return logs >= MIN_LOGS; }

        public boolean giant() { return logs > GIANT_LOGS; }
    }

    /** The trees to fell now, nearest to (fromX, fromZ) first, for a woodcutter of trade level {@code level}. */
    public static List<Tree> fell(List<Tree> trees, int level, int fromX, int fromZ) {
        return fell(trees, level, fromX, fromZ, Set.of());
    }

    /** Keep seed trees first. With a specific bill, leave other species alone. */
    public static List<Tree> fell(List<Tree> trees, int level, int fromX, int fromZ, Set<String> requested) {
        Map<String, List<Tree>> bySpecies = new HashMap<>();
        for (Tree t : trees) bySpecies.computeIfAbsent(t.species(), k -> new ArrayList<>()).add(t);
        Set<Tree> seeds = new HashSet<>();
        for (List<Tree> kind : bySpecies.values()) {
            int keep = kind.size() / SEED_EVERY;
            kind.stream().filter(Tree::grown).sorted(Comparator.comparingInt(Tree::logs).reversed()).limit(keep).forEach(seeds::add);
        }
        List<Tree> out = new ArrayList<>();
        for (Tree t : trees) {
            if (!t.grown() || seeds.contains(t) || (t.giant() && level < GIANT_LEVEL)) continue;
            if (requested.isEmpty() || requested.contains(t.species())) out.add(t);
        }
        out.sort(Comparator.comparingLong(t -> sq(t.x() - fromX) + sq(t.z() - fromZ)));
        return out;
    }

    private static long sq(long v) { return v * v; }
}
