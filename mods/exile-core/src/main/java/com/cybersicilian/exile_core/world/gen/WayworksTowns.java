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

    /**
     * The building tradition of the 512-block cell around block x, z, from the seed, among every tradition. Kept for
     * a caller with no ground to read; {@link #tradition(long, int, int, String)} is the one that suits the place.
     */
    public static String tradition(long worldSeed, int x, int z) {
        return pick(worldSeed, x, z, java.util.List.of(TRADITIONS));
    }

    /**
     * The building tradition of the 512-block cell around block x, z, among the traditions at home in the material
     * region there ({@code material_locality}'s {@code traditions}; #3630): a riad of sandstone in the desert, a reed
     * lodge in the fen, never a tidepool hall a hundred leagues from the sea. Every tradition when the region has none
     * or is unknown (null).
     */
    public static String tradition(long worldSeed, int x, int z, @javax.annotation.Nullable String region) {
        if (region == null) return tradition(worldSeed, x, z);
        return pick(worldSeed, x, z, com.cybersicilian.exile_core.world.locality.Locality.table().traditionsIn(region, TRADITIONS));
    }

    /** The tradition at block x, z in a level: its region read from the generator at the land's height there. */
    public static String tradition(net.minecraft.server.level.ServerLevel level, int x, int z) {
        var chunks = level.getChunkSource();
        return tradition(chunks.getGenerator(), level, chunks.randomState(), level.getSeed(), x, z);
    }

    /**
     * The tradition at block x, z as a structure start sees it: the region from the generator's biome at the land's
     * height. A start and the prefetch around players ask this same question, so they agree on the town.
     */
    public static String tradition(net.minecraft.world.level.chunk.ChunkGenerator gen, net.minecraft.world.level.LevelHeightAccessor height,
                                   net.minecraft.world.level.levelgen.RandomState noise, long worldSeed, int x, int z) {
        int y = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, height, noise);
        var region = com.cybersicilian.exile_core.world.locality.Locality.region(gen.getBiomeSource(), noise.sampler(), x, y, z);
        return tradition(worldSeed, x, z, region == null ? null : region.name());
    }

    private static String pick(long worldSeed, int x, int z, java.util.List<String> among) {
        long region = worldSeed ^ (x >> 9) * 0x9E3779B97F4A7C15L ^ (z >> 9) * 0xC2B2AE3D27D4EB4FL;
        region ^= region >>> 31;
        return among.get((int) Math.floorMod(region * 0xBF58476D1CE4E5B9L >>> 33, (long) among.size()));
    }
}
