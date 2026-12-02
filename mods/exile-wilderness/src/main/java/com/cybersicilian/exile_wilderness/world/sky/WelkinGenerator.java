package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.island.PaintedBiomeSource;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Welkin's generator ({@code exile_wilderness:welkin}): a noise generator on the overworld's own terrain
 * (SkyWiring) that leaves a chunk empty when no ground near it can reach the Welkin's floor. Most of the Welkin is open
 * cloud sea, so most chunks cost nothing; only chunks round a mountain that pierces the clouds run the noise. With a
 * painted biome source, the floating islands that name a biome (the major islands' sky isle) get it over themselves.
 */
public final class WelkinGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<WelkinGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)
    ).apply(i, WelkinGenerator::new));

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> TYPES =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ExileWilderness.MODID);

    static {
        TYPES.register("welkin", () -> CODEC);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    public WelkinGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings) {
        super(biomes, settings);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> createBiomes(RandomState random, Blender blender, StructureManager structures,
            ChunkAccess chunk) {
        CompletableFuture<ChunkAccess> filled = super.createBiomes(random, blender, structures, chunk);
        if (!(getBiomeSource() instanceof PaintedBiomeSource painted)) {
            return filled;
        }
        return filled.thenApply(c -> painted.paint(c, structures, random.sampler()));
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures,
            ChunkAccess chunk) {
        if (!SkyWiring.mayReach(chunk.getPos(), chunk.getMinBuildHeight())) {
            return CompletableFuture.completedFuture(chunk);
        }
        return super.fillFromNoise(blender, random, structures, chunk);
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
        if (chunk.getHighestFilledSectionIndex() < 0) {
            return; // open sky: no surface to build
        }
        super.buildSurface(region, structures, random, chunk);
    }
}
