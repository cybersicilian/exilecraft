package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.UnaryOperator;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Saved identity of the Wayworks Overworld. SkyWiring binds its relief to the world's seeded
 * router before the ring surveys. Keep noise fill, terrain queries, structures, carvers and
 * decoration on that one router, including the pack's biome source after RingInstaller runs.
 */
public final class WayworksGenerator extends NoiseBasedChunkGenerator {
    private final boolean living;
    /**
     * Geography reads the land's height by a surface search on the terrain's density (the drainage plan's reading,
     * LandSurface) rather than filling every noise cell up the column (TerrainHeight): several times fewer noise reads
     * for the region survey, which held a new world's prep for about three minutes (#3452). Answers can differ from the
     * full fill by a block, so region borders and names can too: saved worlds lack the field and keep the full fill.
     */
    private final boolean quickTerrain;
    private static final MapCodec<WayworksGenerator> CODEC = version(false);
    private static final MapCodec<WayworksGenerator> LIVING = version(true);

    private static MapCodec<WayworksGenerator> version(boolean living) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings),
            Codec.BOOL.optionalFieldOf("quick_terrain_reads", false).forGetter(g -> g.quickTerrain)
    ).apply(i, (source, settings, quick) -> new WayworksGenerator(source, settings, living, quick)));
    }

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ExileWilderness.MODID);
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> FUNCTIONS =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    public static void register(IEventBus bus) {
        GENERATORS.register("wayworks", () -> CODEC);
        GENERATORS.register("wayworks_living", () -> LIVING);
        FUNCTIONS.register("wayworks_spans", () -> SpanDensity.DATA);
        FUNCTIONS.register("wayworks_offset", () -> WayworksOffset.DATA);
        GENERATORS.register(bus);
        FUNCTIONS.register(bus);
    }

    private WayworksGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings, boolean living,
                              boolean quickTerrain) {
        super(biomes, settings);
        this.living = living;
        this.quickTerrain = quickTerrain;
    }

    /** Whether this world's geography reads heights by surface search ({@link #quickTerrain}). */
    public static boolean quickTerrain(ChunkGenerator generator) {
        return generator instanceof WayworksGenerator w && w.quickTerrain;
    }

    public static boolean living(ChunkGenerator generator) {
        return generator instanceof WayworksGenerator w && w.living;
    }

    private volatile Waterside waterside;

    public int finish(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.ChunkPos chunk,
                      com.cybersicilian.exile_wilderness.geo.drainage.Channel.Columns channels) {
        if (!living) return 0;
        if (waterside == null) synchronized (this) {
            if (waterside == null) waterside = new Waterside(level.getSeed());
        }
        return waterside.finish(level,chunk,channels);
    }

    public UnaryOperator<DensityFunction> relief(long seed) {
        var sea = RingInstaller.sea();
        int shore = sea.on() ? sea.radius() - sea.shore() : Integer.MAX_VALUE;
        WayworksTerrain terrain = new WayworksTerrain(seed, shore, living);
        return inner -> DensityFunctions.flatCache(new WayworksOffset(inner, terrain));
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return living ? LIVING : CODEC;
    }
}
