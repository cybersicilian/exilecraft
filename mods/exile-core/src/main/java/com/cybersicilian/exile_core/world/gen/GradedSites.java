package com.cybersicilian.exile_core.world.gen;

import net.minecraft.world.level.chunk.ChunkGenerator;

/**
 * Where the world's generator levelled the land for a structure start before anything was built (Wayworks' graded
 * sites, #3488). A start on a graded site skips its search for dry, level ground: the generator already made it, at the
 * placement's chunk middle. Generators that grade nothing answer false, and callers keep their own search.
 */
public final class GradedSites {
    /** Asks a generator whether the start chunk whose middle is at block x, z stands on ground it graded. */
    public interface Grader {
        boolean graded(ChunkGenerator generator, int blockX, int blockZ);
    }

    private static volatile Grader grader = (generator, x, z) -> false;

    private GradedSites() {}

    public static void install(Grader g) {
        grader = g;
    }

    public static boolean graded(ChunkGenerator generator, int blockX, int blockZ) {
        return grader.graded(generator, blockX, blockZ);
    }
}
