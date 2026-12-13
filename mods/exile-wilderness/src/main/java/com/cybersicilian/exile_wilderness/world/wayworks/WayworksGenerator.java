package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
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
    private static final MapCodec<WayworksGenerator> CODEC = version(false);
    private static final MapCodec<WayworksGenerator> LIVING = version(true);

    private static MapCodec<WayworksGenerator> version(boolean living) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)
    ).apply(i, (source, settings) -> new WayworksGenerator(source, settings, living)));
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

    private WayworksGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings, boolean living) {
        super(biomes, settings);
        this.living = living;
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
