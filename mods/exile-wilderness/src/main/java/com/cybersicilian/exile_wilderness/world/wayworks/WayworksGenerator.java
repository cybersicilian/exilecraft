package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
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
    /**
     * Wayworks levels the land for chosen structure starts before they generate (SitePads, #3488), so settlements stop
     * searching for dry, level ground. It shapes the terrain, so saved worlds lack the field and keep their land.
     */
    private final boolean gradedSites;
    private final boolean terraces;
    private volatile SitePads pads;
    private static final MapCodec<WayworksGenerator> CODEC = version(false);
    private static final MapCodec<WayworksGenerator> LIVING = version(true);

    private static MapCodec<WayworksGenerator> version(boolean living) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings),
            Codec.BOOL.optionalFieldOf("quick_terrain_reads", false).forGetter(g -> g.quickTerrain),
            Codec.BOOL.optionalFieldOf("graded_sites", false).forGetter(g -> g.gradedSites),
            Codec.BOOL.optionalFieldOf("terraces", false).forGetter(g -> g.terraces)
    ).apply(i, (source, settings, quick, graded, terraces) -> new WayworksGenerator(source, settings, living, quick, graded, terraces)));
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
        com.cybersicilian.exile_core.world.gen.GradedSites.install(WayworksGenerator::graded, g -> g instanceof WayworksGenerator w && w.terraces);
        FUNCTIONS.register(bus);
    }

    private WayworksGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings, boolean living,
                              boolean quickTerrain, boolean gradedSites, boolean terraces) {
        super(biomes, settings);
        this.living = living;
        this.quickTerrain = quickTerrain;
        this.gradedSites = gradedSites;
        this.terraces = terraces;
    }

    /** This world's graded sites, or null. */
    static SitePads pads(ChunkGenerator generator) {
        return generator instanceof WayworksGenerator w ? w.pads : null;
    }

    /** Whether the start whose chunk middle is block x, z stands on a pad this world levelled for it (#3488). */
    public static boolean graded(ChunkGenerator generator, int x, int z) {
        return generator instanceof WayworksGenerator w && w.pads != null && w.pads.graded(x, z);
    }

    /** Whether this world's geography reads heights by surface search ({@link #quickTerrain}). */
    public static boolean quickTerrain(ChunkGenerator generator) {
        return generator instanceof WayworksGenerator w && w.quickTerrain;
    }

    public static boolean living(ChunkGenerator generator) {
        return generator instanceof WayworksGenerator w && w.living;
    }

    private volatile StructureStarts starts;
    private static final boolean INDEX = !Boolean.getBoolean("exile.wayworks.fullScan");

    public List<Holder<StructureSet>> candidates(List<Holder<StructureSet>> all,long seed,ChunkPos at) {
        if (!terraces || !INDEX) return all;
        var current=starts;
        if (current==null || current.registry!=all || current.seed!=seed) {
            starts=current=new StructureStarts(all,seed);
        }
        return current.index.at(at.x,at.z);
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

    public UnaryOperator<DensityFunction> relief(net.minecraft.server.level.ServerLevel level) {
        long seed = level.getSeed();
        var sea = RingInstaller.sea();
        int shore = sea.on() ? sea.radius() - sea.shore() : Integer.MAX_VALUE;
        if (gradedSites && pads == null) pads = SitePads.of(level, terraces);
        WayworksTerrain terrain = new WayworksTerrain(seed, shore, living);
        SitePads graded = gradedSites ? pads : null;
        return inner -> DensityFunctions.flatCache(new WayworksOffset(inner, terrain, graded));
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return living ? LIVING : CODEC;
    }
}
