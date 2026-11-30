package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where a monster's level comes from (Content design spec: one level 1 to 100, from where it spawns). A band maps
 * one place key to a level range; when several match, the most specific wins: the creature itself, then the
 * structure it spawned in, then the biome, then the dimension. Within a band the level is rolled uniformly.
 */
public final class LevelBands {
    /** What a band's key names, most specific first (declaration order is the priority). */
    public enum Scope { ENTITY, STRUCTURE, BIOME, DIMENSION }

    /** One band: a key in its scope ("aether:silver_dungeon", "#minecraft:is_ocean") and a level range. */
    public record Band(Scope scope, String key, int min, int max) {
        public Band {
            if (min < 1 || max > 100 || min > max) throw new IllegalArgumentException("level band " + min + "-" + max);
        }

        /** The act's band (Scaling.ACT_BANDS), for data that names an act instead of numbers. */
        public static Band ofAct(Scope scope, String key, int act) {
            int[] b = Scaling.ACT_BANDS[Math.max(0, Math.min(Scaling.ACT_BANDS.length - 1, act))];
            return new Band(scope, key, b[0], b[1]);
        }
    }

    private LevelBands() {}

    /** The most specific band whose key the place matches, or empty; among equals, the first listed. */
    public static Optional<Band> pick(List<Band> bands, Predicate<Band> matches) {
        Band best = null;
        for (Band b : bands) {
            if ((best == null || b.scope().ordinal() < best.scope().ordinal()) && matches.test(b)) best = b;
        }
        return Optional.ofNullable(best);
    }

    /** A level in the band for a uniform roll in [0, 1). */
    public static int roll(Band band, double unit) {
        int span = band.max() - band.min() + 1;
        return band.min() + Math.min(span - 1, (int) Math.floor(Math.max(0, unit) * span));
    }
}
