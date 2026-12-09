package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaChannel;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaPlan;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The overworld's lava streams (docs/worldgen.md § Lava), worked out right after the water's plan from the same
 * reading: vents on the summits of {@code #exile_wilderness:lava_vents} biomes, flows down the water's routes. Not
 * cached in the level: a few thousand biome reads at most, a fraction of a second.
 */
final class Lava {
    static final ResourceLocation CONFIG = ExileWilderness.id("drainage/lava.json");
    /** Biomes whose summits hold vents: Terralith's volcanic peaks, crater and caldera; add any other accent here. */
    static final TagKey<Biome> VENTS = TagKey.create(Registries.BIOME, ExileWilderness.id("lava_vents"));

    private Lava() {
    }

    /** The lava drawn over the water's plan, or null when it is off or fails (the water stands either way). */
    static LavaChannel plan(MinecraftServer server, ChunkGenerator generator, RandomState random, Channel water,
                            LandSurface land, long seed) {
        try {
            LavaConfig config = config(server);
            if (!config.enabled()) {
                return null;
            }
            DrainageGrid g = water.plan().grid();
            BiomeSource biomes = generator.getBiomeSource();
            Climate.Sampler sampler = random.sampler();
            long t0 = System.nanoTime();
            LavaPlan plan = LavaPlan.solve(water.plan(), k -> {
                int x = (int) g.centre(g.col(k));
                int z = (int) g.centre(g.row(k));
                return biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(g.surface()[k]), QuartPos.fromBlock(z),
                        sampler).is(VENTS);
            }, config, seed);
            int cells = plan.flows().stream().mapToInt(f -> f.cells().length).sum();
            ExileWilderness.LOGGER.info("Lava: {} vents send {} flows over {} cells, in {} ms.", plan.vents(),
                    plan.flows().size(), cells, (System.nanoTime() - t0) / 1_000_000);
            return plan.flows().isEmpty() ? null : new LavaChannel(plan, water, land::surfaceNear, seed);
        } catch (RuntimeException ex) {
            ExileWilderness.LOGGER.error("Lava: the plan failed; no lava streams this start.", ex);
            return null;
        }
    }

    private static LavaConfig config(MinecraftServer server) {
        Optional<Resource> res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            return LavaConfig.DEFAULT;
        }
        try (InputStream in = res.get().open()) {
            return LavaConfig.parse(JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (java.io.IOException | RuntimeException ex) {
            ExileWilderness.LOGGER.warn("Lava: can't read {}; using the defaults.", CONFIG, ex);
            return LavaConfig.DEFAULT;
        }
    }
}
