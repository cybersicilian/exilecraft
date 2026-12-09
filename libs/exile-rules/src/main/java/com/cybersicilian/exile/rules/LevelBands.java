package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where a monster's level comes from (Content design spec: one level, 1 to 999 since #1835, from where it spawns). A band maps
 * one place key to a level range. The place comes first (Ian's card, 2026-12-06; docs/progression/balance.md § 5): a
 * biome band, then the globe ring the creature stands in, then its dimension, and only where no place names it, the
 * creature's own band. A structure is a floor on top of that: inside a dungeon the level is at least the dungeon's
 * band, but a low structure in a hard ring doesn't make its foes easy. Within a band the level is rolled uniformly.
 */
public final class LevelBands {
    /**
     * What a band's key names. STRUCTURE is the floor; the rest are tried most specific first, in declaration order.
     * RING is the overworld's ring around the Foundry ({@code wake}, {@code settling}, ... {@code default}).
     */
    public enum Scope { STRUCTURE, BIOME, RING, DIMENSION, ENTITY }

    /** One band: a key in its scope ("aether:silver_dungeon", "#minecraft:is_ocean") and a level range. */
    public record Band(Scope scope, String key, int min, int max) {
        public Band {
            if (min < 1 || max > Scaling.MAX_LEVEL || min > max) throw new IllegalArgumentException("level band " + min + "-" + max);
        }

        /** The act's band (Scaling.ACT_BANDS), for data that names an act instead of numbers. */
        public static Band ofAct(Scope scope, String key, int act) {
            int[] b = Scaling.ACT_BANDS[Math.max(0, Math.min(Scaling.ACT_BANDS.length - 1, act))];
            return new Band(scope, key, b[0], b[1]);
        }
    }

    private LevelBands() {}

    /**
     * The band for a place: the most specific non-structure band the place matches (among equals, the first listed),
     * raised to the most specific structure band when that one starts at least as high; or empty.
     */
    public static Optional<Band> pick(List<Band> bands, Predicate<Band> matches) {
        Band best = null;
        Band floor = null;
        for (Band b : bands) {
            if (b.scope() == Scope.STRUCTURE) {
                if (floor == null && matches.test(b)) floor = b;
            } else if ((best == null || b.scope().ordinal() < best.scope().ordinal()) && matches.test(b)) {
                best = b;
            }
        }
        if (floor != null && (best == null || floor.min() >= best.min())) return Optional.of(floor);
        return Optional.ofNullable(best);
    }

    /** A level in the band for a uniform roll in [0, 1). */
    public static int roll(Band band, double unit) {
        int span = band.max() - band.min() + 1;
        return band.min() + Math.min(span - 1, (int) Math.floor(Math.max(0, unit) * span));
    }
}
