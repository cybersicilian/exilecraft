package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Fathom's generator ({@code exile_wilderness:fathom}): a noise generator on the sea floor {@link FathomWiring}
 * gives it, which fills a chunk with plain rock, without reading any noise, when no column near it opens onto the
 * abyss. Most of the Fathom lies under land, shelf and the overworld's own deeps, so most chunks cost a fill; only
 * chunks round a basin run the noise. The Welkin's generator skips open sky the same way.
 */
public final class FathomGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<FathomGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)
    ).apply(i, FathomGenerator::new));

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> TYPES =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ExileWilderness.MODID);
    /** How far past a chunk's edge a basin still makes it worth the noise: its wall slopes into the chunk. */
    private static final int MARGIN = 24;

    static {
        TYPES.register("fathom", () -> CODEC);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    public FathomGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings) {
        super(biomes, settings);
        // Sea all the way down: vanilla's picker would pour lava under y -54.
        net.minecraft.world.level.levelgen.Aquifer.FluidStatus sea = new net.minecraft.world.level.levelgen.Aquifer.FluidStatus(
                settings.value().seaLevel(), settings.value().defaultFluid());
        ((com.cybersicilian.exile_wilderness.mixin.FluidPickerAccessor) (Object) this)
                .exile$setGlobalFluidPicker(() -> (x, y, z) -> sea);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** Whether any column in this chunk, or within {@link #MARGIN} of it, opens onto the abyss. */
    static boolean nearAbyss(ChunkPos chunk) {
        if (!SeaDeeps.fathomOpen()) {
            return false;
        }
        int x0 = chunk.getMinBlockX() - MARGIN;
        int z0 = chunk.getMinBlockZ() - MARGIN;
        for (int dx = 0; dx <= 16 + 2 * MARGIN; dx += 8) {
            for (int dz = 0; dz <= 16 + 2 * MARGIN; dz += 8) {
                if (SeaDeeps.share(x0 + dx, z0 + dz) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // Match the all-rock shortcut at chunk granularity, including negative chunk coordinates.
    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        if (nearAbyss(new ChunkPos(x >> 4, z >> 4))) {
            return heightOf(super.getBaseColumn(x, z, level, random), type, level);
        }
        return type.isOpaque().test(generatorSettings().value().defaultBlock())
                ? level.getMaxBuildHeight() : level.getMinBuildHeight();
    }

    /** Heightmaps name the first matching block from the top, plus one; water is only ground for
     * predicates that actually include it. Use the very same noise column returned to callers, rather
     * than an analytic floor (which misses interpolated edges and overhangs) or a shared height cache. */
    static int heightOf(NoiseColumn column, Heightmap.Types type, LevelHeightAccessor level) {
        if (column != null) {
            for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
                if (type.isOpaque().test(column.getBlock(y))) return y + 1;
            }
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        if (nearAbyss(new ChunkPos(x >> 4, z >> 4))) {
            return super.getBaseColumn(x, z, level, random);
        }
        BlockState[] blocks = new BlockState[level.getHeight()];
        Arrays.fill(blocks, generatorSettings().value().defaultBlock());
        return new NoiseColumn(level.getMinBuildHeight(), blocks);
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures,
            ChunkAccess chunk) {
        if (nearAbyss(chunk.getPos())) {
            return super.fillFromNoise(blender, random, structures, chunk);
        }
        BlockState rock = generatorSettings().value().defaultBlock();
        for (LevelChunkSection section : chunk.getSections()) {
            section.acquire();
            try {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            section.setBlockState(x, y, z, rock, false);
                        }
                    }
                }
            } finally {
                section.release();
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
        if (nearAbyss(chunk.getPos())) {
            super.buildSurface(region, structures, random, chunk);
        }
    }
}
