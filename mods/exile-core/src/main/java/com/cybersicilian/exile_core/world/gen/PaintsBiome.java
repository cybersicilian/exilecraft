package com.cybersicilian.exile_core.world.gen;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * A structure that wears a biome of its own over its box, where the dimension's generator paints (the Welkin's
 * {@code exile_wilderness:painted} biome source): a floating island's Sky Isle, a sky city's isle (#3589). The source
 * paints only biomes it declares ({@code paints} in the dimension's JSON), so a structure naming another keeps the
 * dimension's.
 */
public interface PaintsBiome {
    /** The biome painted over this structure's box; empty for none. */
    Optional<Holder<Biome>> paints();
}
