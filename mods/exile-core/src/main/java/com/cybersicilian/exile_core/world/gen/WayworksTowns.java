package com.cybersicilian.exile_core.world.gen;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Whole Wayworks towns compiled while the world is played (#3488): the host runs Wayworks' town helper and each town is
 * planned from its own start's seed. A settlement asks here for its town; without a helper (or past the wait) it takes
 * the compiled library's town for its size and tradition. The seed and the region's tradition are fixed here, so the
 * prefetch around players and the start itself ask for the same town.
 */
public final class WayworksTowns {
    /** The building traditions Wayworks builds in (its traditions.py keys), in the library's order. */
    public static final String[] TRADITIONS = {"crown", "hearth", "forge", "root", "tide", "watch", "warren", "cinder", "sun",
            "hollow", "fen", "fell", "light"};

    /** Compiles towns on the host. */
    public interface Source {
        /** The template of this town once it is compiled, waiting at most {@code waitMillis} for it; empty past that. */
        Optional<ResourceLocation> town(String size, String tradition, long seed, long waitMillis);

        /**
         * One freestanding Wayworks site (wayworks sites.py: a tower, keep, camp, dungeon or natural feature) once it
         * is compiled, waiting at most {@code waitMillis}; {@code variant} "-" takes the variant from the seed.
         */
        default Optional<Site> site(String kind, String variant, long seed, long waitMillis) {
            return Optional.empty();
        }

        /**
         * One building planned to an outline (the pack's building_worker.py, docs/commissions.md): a Wayworks trade
         * ({@code smithy}, {@code workshop}, ...) in a tradition, on at most {@code width} by {@code depth} of ground,
         * dressed in {@code dress} ({@code role=block,...}; "" keeps the tradition's own). Its template once compiled,
         * waiting at most {@code waitMillis}; empty while it is not, and always on a host without the helper.
         */
        default Optional<ResourceLocation> building(String trade, String tradition, int width, int depth, long seed, String dress, long waitMillis) {
            return Optional.empty();
        }

        /** Whether this host can plan buildings at all: false sends a commission to the pack's own templates. */
        default boolean plansBuildings() {
            return false;
        }
    }

    /** A site's template and how many of its layers lie under the ground it stands on. */
    public record Site(ResourceLocation template, int depth) {}

    public static Optional<Site> site(String kind, String variant, long seed, long waitMillis) {
        return source.site(kind, variant, seed, waitMillis);
    }

    public static Optional<ResourceLocation> building(String trade, String tradition, int width, int depth, long seed, String dress, long waitMillis) {
        return source.building(trade, tradition, width, depth, seed, dress, waitMillis);
    }

    public static boolean plansBuildings() {
        return source.plansBuildings();
    }

    private static volatile Source source = (size, tradition, seed, wait) -> Optional.empty();

    private WayworksTowns() {}

    public static void install(Source s) {
        source = s;
    }

    public static Optional<ResourceLocation> town(String size, String tradition, long seed, long waitMillis) {
        return source.town(size, tradition, seed, waitMillis);
    }

    /** A start's own town seed: the world's seed and its start chunk. */
    public static long seed(long worldSeed, int chunkX, int chunkZ) {
        long h = worldSeed ^ (chunkX * 0x9E3779B97F4A7C15L) ^ (chunkZ * 0xC2B2AE3D27D4EB4FL) ^ 0x5741595752L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        return h ^ (h >>> 33);
    }

    /** The building tradition of the region around block x, z: one per 512-block cell, from the seed. */
    public static String tradition(long worldSeed, int x, int z) {
        long region = worldSeed ^ (x >> 9) * 0x9E3779B97F4A7C15L ^ (z >> 9) * 0xC2B2AE3D27D4EB4FL;
        region ^= region >>> 31;
        return TRADITIONS[(int) Math.floorMod(region * 0xBF58476D1CE4E5B9L >>> 33, (long) TRADITIONS.length)];
    }
}
