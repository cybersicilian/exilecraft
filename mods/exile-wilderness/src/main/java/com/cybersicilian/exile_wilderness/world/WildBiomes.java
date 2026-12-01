package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public final class WildBiomes {
    public static final ResourceKey<Biome> REDWOOD_GROVE = key("redwood_grove");
    /** The Wake ring's own (docs/biomes.md): river flats with rush beds, chalk hills with flint, a hazel coppice. */
    public static final ResourceKey<Biome> SEDGEMERE = key("sedgemere");
    public static final ResourceKey<Biome> CHALK_DOWNS = key("chalk_downs");
    public static final ResourceKey<Biome> HAZEL_COPPICE = key("hazel_coppice");
    /** A deep cave biome lit by foxfire, home of the Spore Cow and the glowworm; it replaced mushroom fields. */
    public static final ResourceKey<Biome> FOXFIRE_HOLLOWS = key("foxfire_hollows");
    /** The open sea past the land's circle, out to where the world wraps (world/sea/BoundarySea). */
    public static final ResourceKey<Biome> BOUNDARY_SEA = key("boundary_sea");

    private static ResourceKey<Biome> key(String name) {
        return ResourceKey.create(Registries.BIOME, ExileWilderness.id(name));
    }

    private WildBiomes() {
    }
}
