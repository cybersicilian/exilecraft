package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.world.globe.GlobeDensity;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/**
 * Where the rich ore deposits are tried, from the world seed alone (#1674; docs/lore-generation.md, "What the
 * geography gives the history"). Vanilla's rarity filter rolls each chunk from the decoration seed and the feature's
 * place in its step, which nothing outside chunk generation can know; this plan rolls the same odds (one chunk in
 * {@code chance}, anywhere in the chunk) from the seed, the ore and the chunk, so the history can read the ore bodies
 * of a land before any chunk generates and the deposit features then stand where it read them
 * ({@link OrePlanPlacement}). No Minecraft types: a pure function, usable at seed time and in plain tests. The same
 * plan places the landforms the history reads as cave mouths and volcanic ground; "ore" is then the landform's name.
 *
 * <p>A planned spot is where a deposit is tried. The placed feature's later holds (ring, country rock, biome) and the
 * ore's depths still decide whether it forms, so a reader applies the same ring and rock holds to these spots.
 */
public final class OrePlan {
    private OrePlan() {}

    /** A planned spot, in blocks. */
    public record Spot(int x, int z) {
    }

    /**
     * The spot a deposit of {@code ore} is tried at in chunk ({@code chunkX}, {@code chunkZ}), packed as
     * {@code x << 32 | z & 0xFFFFFFFF} in blocks; empty in the chunks the plan passes over.
     */
    public static OptionalLong at(long seed, String ore, int chance, int chunkX, int chunkZ) {
        long h = mix(seed, ore, chunkX, chunkZ);
        if (chance > 1 && Long.remainderUnsigned(h, chance) != 0) return OptionalLong.empty();
        long r = mix(h, ore, chunkZ, chunkX);
        int x = (chunkX << 4) + (int) (r & 15);
        int z = (chunkZ << 4) + (int) ((r >>> 4) & 15);
        return OptionalLong.of(((long) x << 32) | (z & 0xFFFFFFFFL));
    }

    /**
     * As {@link #at(long, String, int, int, int)}, thinned on the ball (#1617): a planned landform, counted per area,
     * is kept with the share of the map's area the ball has there ({@link GlobeDensity#keep}), so it stands as thick
     * per area of ball from the Wake to the Outlands. A {@code sphereRadius} of 0 thins nothing.
     */
    public static OptionalLong at(long seed, String ore, int chance, double sphereRadius, int chunkX, int chunkZ) {
        OptionalLong at = at(seed, ore, chance, chunkX, chunkZ);
        if (at.isEmpty() || sphereRadius <= 0) return at;
        return GlobeDensity.keep(seed, ore.hashCode(), chunkX, chunkZ, sphereRadius) ? at : OptionalLong.empty();
    }

    /** Every planned spot of {@code ore} in the block rectangle from (x0, z0) to (x1, z1) inclusive, in chunk order. */
    public static List<Spot> within(long seed, String ore, int chance, int x0, int z0, int x1, int z1) {
        return within(seed, ore, chance, 0, x0, z0, x1, z1);
    }

    /** As above, thinned on a ball of {@code sphereRadius} (0 for none). */
    public static List<Spot> within(long seed, String ore, int chance, double sphereRadius, int x0, int z0, int x1,
                                    int z1) {
        List<Spot> out = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                OptionalLong at = at(seed, ore, chance, sphereRadius, cx, cz);
                if (at.isEmpty()) continue;
                int x = (int) (at.getAsLong() >> 32), z = (int) at.getAsLong();
                if (x >= x0 && x <= x1 && z >= z0 && z <= z1) out.add(new Spot(x, z));
            }
        }
        return out;
    }

    private static long mix(long seed, String ore, int a, int b) {
        long h = seed ^ 0x6F72655F706C616EL;   // "ore_plan"
        h = (h ^ ore.hashCode()) * 0x9E3779B97F4A7C15L;
        h = (h ^ (h >>> 32) ^ a) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 29) ^ b) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}
