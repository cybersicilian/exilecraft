package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/** Frontier biome keys. The biomes themselves are data: data/exile_frontier/worldgen/biome. */
public final class FrontierBiomes {
    public static final ResourceKey<Biome> VERDIGRIS_WILDS =
            ResourceKey.create(Registries.BIOME, ExileFrontier.id("verdigris_wilds"));
    /** Violet, glittering dunes in eternal twilight, with the ziggurat at their heart (docs/ziggurat.md). */
    public static final ResourceKey<Biome> SCINTILLANT_SANDS =
            ResourceKey.create(Registries.BIOME, ExileFrontier.id("scintillant_sands"));
    /** Sour ground that spreads by contact, with the heart hollows of the Discord Hearts (#3003). */
    public static final ResourceKey<Biome> DISSONANCE =
            ResourceKey.create(Registries.BIOME, ExileFrontier.id("dissonance"));

    private FrontierBiomes() {
    }
}
