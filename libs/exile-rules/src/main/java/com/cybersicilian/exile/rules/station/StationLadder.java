package com.cybersicilian.exile.rules.station;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/**
 * A crafting station family's tiers, in order (docs/crafting-stations.md). Which tier a station works at is decided
 * by three things, each soft:
 * <ol>
 *   <li><b>What is built</b> ({@link #built}): the block (an upgrade in place swaps it for the next tier's), the parts
 *   touching it (its multiblock, scanned as a workshop room of {@link #domain}) and whether it stands in its family's
 *   dedicated workroom. A tier whose parts are missing falls back to the best tier that stands.</li>
 *   <li><b>The crafter's act</b> ({@link #usable}): a tier past the act the crafter has reached works as the highest
 *   tier their act allows.</li>
 *   <li><b>The crafter's skill</b> ({@link #grade}) affects the quality and extra yield of the result.
 *   Every complete set worked on that surface still makes the specified result.</li>
 * </ol>
 * A recipe needs the lowest tier whose surface holds its kinds and whose ring fits its pattern ({@link #needs}).
 * Pure: the game supplies the scan, the act and the levels. Nothing here knows a block, a mod or a family.
 *
 * @param family the family's id (the workroom tag's name)
 * @param domain the workshop domain whose tags name the parts ({@code exile_core:workshop/<domain>/<kind>})
 */
public record StationLadder(String family, String domain, List<StationTier> tiers) {
    public StationLadder {
        tiers = List.copyOf(tiers);
        if (tiers.isEmpty()) throw new IllegalArgumentException(family + ": no tiers");
        for (int i = 0; i < tiers.size(); i++) {
            StationTier t = tiers.get(i);
            if (t.rank() != i + 1) throw new IllegalArgumentException(family + ": tier " + (i + 1) + " is ranked " + t.rank());
            if (i == 0) continue;
            StationTier below = tiers.get(i - 1);
            // a later tier never takes away: as many places, as big a ring, as fine a grade
            if (t.places() < below.places() || t.ring() < below.ring() || t.grade().compareTo(below.grade()) < 0
                    || t.act() < below.act()) {
                throw new IllegalArgumentException(family + ": tier " + t.rank() + " is below tier " + below.rank());
            }
        }
    }

    /** The tier of {@code rank}, clamped to the ladder. */
    public StationTier tier(int rank) { return tiers.get(Math.max(1, Math.min(tiers.size(), rank)) - 1); }

    public int top() { return tiers.size(); }

    /** Whether any tier stands on this station block. */
    public boolean has(String station) { return blockRank(station) > 0; }

    /** The highest tier this station block can reach, or 0 when no tier stands on it. */
    public int blockRank(String station) {
        int best = 0;
        for (StationTier t : tiers) if (t.station().equals(station)) best = t.rank();
        return best;
    }

    /** The tier after the last one standing on {@code station}, if its block differs: the upgrade in place. */
    public java.util.Optional<StationTier> upgrade(String station) {
        int r = blockRank(station);
        if (r == 0 || r >= tiers.size()) return java.util.Optional.empty();
        StationTier next = tiers.get(r);
        return next.station().equals(station) ? java.util.Optional.empty() : java.util.Optional.of(next);
    }

    /**
     * The best tier a station of this block stands at: the highest tier up to {@code blockRank} whose parts touch it
     * ({@code kinds}) and whose workroom, if it asks for one, is there; tier 1 at least.
     */
    public int built(int blockRank, Set<String> kinds, boolean dedicated) {
        for (int r = Math.min(blockRank, tiers.size()); r > 1; r--) if (tier(r).standsIn(kinds, dedicated)) return r;
        return 1;
    }

    /** The tier a crafter who has reached {@code act} works a station {@code built} at: no higher than their act allows. */
    public int usable(int built, int act) {
        for (int r = Math.min(built, tiers.size()); r > 1; r--) if (tier(r).act() <= act) return r;
        return 1;
    }

    /** The lowest tier whose surface takes a recipe of {@code kinds} ingredient kinds in a pattern of {@code ring}. */
    public OptionalInt needs(int ring, int kinds) {
        for (StationTier t : tiers) if (t.ring() >= ring && t.places() >= kinds) return OptionalInt.of(t.rank());
        return OptionalInt.empty();
    }

    /**
     * The grade work at tier {@code rank} comes out at for a crafter of {@code skillLevel}: the tier's grade, one
     * grade lower for each ten levels (or part of ten) short of the tier's level, never below Rough.
     */
    public ForgeQuality grade(int rank, int skillLevel) {
        StationTier t = tier(rank);
        int shortBy = Math.max(0, t.level() - skillLevel);
        int drop = (shortBy + 9) / 10;
        return ForgeQuality.values()[Math.max(0, t.grade().ordinal() - drop)];
    }

    /** The grade a crafter whose act allows tier {@code usable} gets at a station built to {@code built}. */
    public ForgeQuality grade(int built, int usable, int skillLevel) {
        return grade(Math.min(built, Math.max(1, usable)), skillLevel);
    }

    /** Strokes of the work verb a set of {@code units} ingredient units takes at tier {@code rank}: one at least. */
    public int strokes(int rank, int units) {
        int per = tier(rank).unitsPerStroke();
        return Math.max(1, (units + per - 1) / per);
    }

    /** A rating changes only the extra-piece chance. Never remove a piece from the specified output. */
    public static double yieldFactor(int rating, int level) {
        if (rating <= 1 || level >= rating) return 1;
        return .5 + .5 * (Math.max(1, level) - 1) / (rating - 1);
    }

    /** The chance of one extra piece on stackable crafts. */
    public static double extraChance(ForgeQuality grade) {
        return switch (grade) {
            case ROUGH, PLAIN -> 0;
            case FINE -> 0.1;
            case SUPERIOR -> 0.2;
            case MASTERWORK -> 0.3;
        };
    }
}
