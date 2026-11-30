package com.cybersicilian.exile_commons.resident.verbs;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** The specialists' verbs' arithmetic and choices, with no Minecraft types, so they are unit tested. */
public final class VerbRules {
    private VerbRules() {
    }

    /** An open lead the Wayfinder could name: its id, its chapter's act and its order in the chapter. */
    public record Candidate(String id, int act, int order) {
    }

    /** The lead to name: the pinned one while it is open, else the earliest open lead by act, then order, then id. */
    public static Optional<String> nextLead(List<Candidate> open, String pinned) {
        if (pinned != null && open.stream().anyMatch(c -> c.id().equals(pinned))) return Optional.of(pinned);
        return open.stream().min(Comparator.comparingInt(Candidate::act).thenComparingInt(Candidate::order)
                .thenComparing(Candidate::id)).map(Candidate::id);
    }

    /**
     * The Mender's fee before the price level and their mood: {@code perHealth} copper for every point of health
     * missing (rounded up) and ten times that for each sickness they cure. At least 1.
     */
    public static long mendFee(double missing, int sicknesses, long perHealth) {
        long fee = (long) Math.ceil(Math.max(0, missing)) * perHealth + 10L * perHealth * Math.max(0, sicknesses);
        return Math.max(1, fee);
    }

    /**
     * Which of {@code count} fish the Angler wants today: fixed for a town and day, never yesterday's when there is
     * more than one. Days run through every fish in a shuffled order before any comes round again.
     */
    public static int fishOfDay(long townSeed, long day, int count) {
        if (count <= 0) return -1;
        if (count == 1) return 0;
        long cycle = Math.floorDiv(day, count);
        int at = (int) Math.floorMod(day, (long) count);
        int[] order = order(townSeed, cycle, count);
        // The first day of a cycle must not repeat the last of the one before: then its first two swap.
        if (order[0] == order(townSeed, cycle - 1, count)[count - 1]) {
            int t = order[0];
            order[0] = order[1];
            order[1] = t;
        }
        return order[at];
    }

    /** A shuffle of 0..count-1 fixed by the town and cycle. */
    private static int[] order(long seed, long cycle, int count) {
        int[] o = new int[count];
        for (int i = 0; i < count; i++) o[i] = i;
        long h = seed * 0x9E3779B97F4A7C15L + cycle * 0xC2B2AE3D27D4EB4FL;
        for (int i = count - 1; i > 0; i--) {
            h = mix(h + 0x9E3779B97F4A7C15L);
            int j = (int) Math.floorMod(h, (long) (i + 1));
            int t = o[i];
            o[i] = o[j];
            o[j] = t;
        }
        return o;
    }

    private static long mix(long h) {
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        return h ^ (h >>> 32);
    }

    /** How the Herbalist reads the town's air, from its pollution pressure (0 clean to 1 choked). */
    public enum Air { CLEAN, HAZY, SOURING, CHOKED }

    public static Air air(double pressure) {
        if (pressure < 0.15) return Air.CLEAN;
        if (pressure < 0.4) return Air.HAZY;
        if (pressure < 0.7) return Air.SOURING;
        return Air.CHOKED;
    }
}
