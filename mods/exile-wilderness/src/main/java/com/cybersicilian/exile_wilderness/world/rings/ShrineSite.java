package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.world.globe.GlobeSpreadPlacement;
import com.cybersicilian.exile_wilderness.mixin.WindSpreadAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.structure.Structure;

/** A sky-high shrine stands over a tagged mountain. Its floating start often reads Summit Scree instead. */
public final class ShrineSite {
    private static final ResourceLocation WIND = ResourceLocation.fromNamespaceAndPath("goety", "wind_shrine");

    private ShrineSite() {}

    /** Link all eight before moving any parent. Unrelated packs and mismatched grids retain their original rolls. */
    static void link(ServerLevel level) {
        var source = level.getChunkSource();
        if (!(source.getGenerator().getBiomeSource() instanceof RingBiomeSource rings) || rings.layout() == null) return;
        var sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(WIND);
        var shrine = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WIND);
        if (set == null || shrine == null || !(set.placement() instanceof GlobeSpreadPlacement parent)
                || parent.spacing() != 60 || parent.separation() != 20 || parent.gridSalt() != 1321010123) return;
        var linked = new ArrayList<WindSpreadAccessor>();
        for (char slot = 'a'; slot <= 'h'; slot++) {
            var wing = sets.get(WIND.withSuffix("_expansion_" + slot));
            if (wing == null || !(wing.placement() instanceof WindSpreadAccessor link)) return;
            var grid = link.exile$spread();
            if (grid.spacing() != parent.spacing() || grid.separation() != parent.separation()
                    || link.exile$shrineSalt() != parent.gridSalt()) return;
            linked.add(link);
        }
        RandomState random = source.randomState();
        parent.prefer(level.getSeed(), roll -> mountain(roll, parent, rings, random, shrine));
        for (var wing : linked) wing.exile$setSpread(parent);
    }

    /**
     * Sample a two-chunk lattice inside the same random-spread envelope. Only read climate and initial
     * density here. Generating terrain would reenter Goety's shrine blend. Goety still checks the actual
     * start, median surface, water and collisions. A failed search leaves the original roll alone.
     */
    private static ChunkPos mountain(ChunkPos roll, GlobeSpreadPlacement grid, RingBiomeSource rings,
                                     RandomState random, Structure shrine) {
        RingLayout layout = rings.layout();
        if (layout == null || !eligible(layout, roll.getMiddleBlockX(), roll.getMiddleBlockZ())) return roll;
        if (mountainBiome(roll, rings, random, shrine)) return roll;
        int x0 = Math.floorDiv(roll.x, grid.spacing()) * grid.spacing();
        int z0 = Math.floorDiv(roll.z, grid.spacing()) * grid.spacing();
        int width = grid.spacing() - grid.separation();
        var nearby = new ArrayList<ChunkPos>();
        for (int x = x0; x < x0 + width; x += 2) {
            for (int z = z0; z < z0 + width; z += 2) {
                ChunkPos p = new ChunkPos(x, z);
                if (eligible(layout, p.getMiddleBlockX(), p.getMiddleBlockZ())
                        && mountainBiome(p, rings, random, shrine)) nearby.add(p);
            }
        }
        nearby.sort(Comparator.comparingInt(p -> (p.x - roll.x) * (p.x - roll.x) + (p.z - roll.z) * (p.z - roll.z)));
        double best = Double.NEGATIVE_INFINITY;
        ChunkPos selected = roll;
        var density = random.router().initialDensityWithoutJaggedness();
        double[] samples = new double[5];
        for (int i = 0; i < Math.min(10, nearby.size()); i++) {
            ChunkPos p = nearby.get(i);
            int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ();
            // The shrine asks for a median surface of 100 on an 80-block square.
            for (int j = 0; j < samples.length; j++) {
                int dx = j == 1 ? 40 : j == 2 ? -40 : 0;
                int dz = j == 3 ? 40 : j == 4 ? -40 : 0;
                samples[j] = density.compute(new DensityFunction.SinglePointContext(x + dx, 100, z + dz));
            }
            Arrays.sort(samples);
            if (samples[2] > best) {
                best = samples[2];
                selected = p;
            }
        }
        return selected;
    }

    private static boolean mountainBiome(ChunkPos p, RingBiomeSource rings, RandomState random, Structure shrine) {
        return shrine.biomes().contains(rings.columnBiome(p.x * 4 + 2, 222 >> 2, p.z * 4 + 2, random.sampler()));
    }

    public static boolean applies(Structure structure, BiomeSource source, RegistryAccess access) {
        if (!(source instanceof RingBiomeSource rings) || rings.layout() == null
                || !WIND.equals(access.registryOrThrow(Registries.STRUCTURE).getKey(structure))) return false;
        var set = access.registryOrThrow(Registries.STRUCTURE_SET).get(WIND);
        return set != null && set.placement() instanceof GlobeSpreadPlacement;
    }

    /** The chunk must pass even before Goety picks the precise start. Do this before its terrain survey. */
    public static boolean excludesChunk(Structure structure, Structure.GenerationContext ctx) {
        BiomeSource source = ctx.chunkGenerator().getBiomeSource();
        if (!applies(structure, source, ctx.registryAccess())) return false;
        RingLayout layout = ((RingBiomeSource) source).layout();
        return layout != null && !eligible(layout, ctx.chunkPos().getMiddleBlockX(), ctx.chunkPos().getMiddleBlockZ());
    }

    /** Retain the actual structure's predicate and all normal terrain and water checks (#3644). */
    public static boolean allows(Structure.GenerationContext ctx, BlockPos start) {
        RingBiomeSource rings = (RingBiomeSource) ctx.chunkGenerator().getBiomeSource();
        RingLayout layout = rings.layout();
        if (layout == null || !eligible(layout, start.getX(), start.getZ())
                || !eligible(layout, ctx.chunkPos().getMiddleBlockX(), ctx.chunkPos().getMiddleBlockZ())) return false;
        return ctx.validBiome().test(rings.columnBiome(QuartPos.fromBlock(start.getX()), QuartPos.fromBlock(start.getY()),
                QuartPos.fromBlock(start.getZ()), ctx.randomState().sampler()));
    }

    public static boolean eligible(RingLayout layout, int x, int z) {
        String ring = layout.ringName(layout.ringOf(layout.cellAt(x, z)));
        return ring.equals("hardlands") || ring.equals("outlands");
    }
}
