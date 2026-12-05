package com.cybersicilian.exile_wilderness.world.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * A biome's own ground without a surface rule (#1659), drawn from {@link GroundCoverConfig}. Placed with no placement
 * modifiers in the last step, like vanilla's freezing, so it runs once for every chunk that holds the biome and checks
 * each column itself; it writes only inside its own chunk. The surface is the world-generation heightmap (the ground
 * before trees and plants), so a column under water is left alone.
 */
public class GroundCoverFeature extends Feature<GroundCoverConfig> {
    /** How far out the dune fade looks for the biome's edge. */
    private static final int EDGE = 12;
    /** How far down from the heightmap a column may look for its ground (past snow, plants and placed blocks). */
    private static final int SEEK = 6;
    private static volatile Noise noise;

    private record Noise(long seed, SimplexNoise swell, SimplexNoise warp, SimplexNoise dip) {
    }

    public GroundCoverFeature() {
        super(GroundCoverConfig.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<GroundCoverConfig> ctx) {
        WorldGenLevel level = ctx.level();
        GroundCoverConfig c = ctx.config();
        RandomSource random = ctx.random();
        Noise n = noise(level.getSeed());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int ox = ctx.origin().getX() & ~15, oz = ctx.origin().getZ() & ~15;
        boolean placed = false;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int x = ox + i, z = oz + j;
                int top = ground(level, c, p, x, z);
                if (top == Integer.MIN_VALUE) {
                    continue;
                }
                int d = 0;
                for (GroundCoverConfig.Layer layer : c.layers()) {
                    int depth = layer.depth().sample(random);
                    for (int k = 0; k < depth; k++, d++) {
                        replace(level, c, p.set(x, top - d, z), layer.state(), random);
                    }
                }
                c.strata().ifPresent(s -> {
                    int shift = s.dip() == 0 ? 0 : (int) Math.round(s.dip() * n.dip().getValue(x / 220.0, z / 220.0));
                    for (int k = c.layersDepth(); k < s.depth(); k++) {
                        int y = top - k;
                        replace(level, c, p.set(x, y, z), s.at(y + shift), random);
                    }
                });
                if (c.dunes() > 0 && !c.layers().isEmpty()) {
                    int h = (int) Math.round(duneHeight(n, c.dunes(), x, z) * edgeFade(level, c, x, top, z));
                    BlockStateProvider sand = c.layers().getFirst().state();
                    for (int k = 1; k <= h; k++) {
                        p.set(x, top + k, z);
                        if (level.isEmptyBlock(p)) {
                            level.setBlock(p, sand.getState(random, p), 2);
                        }
                    }
                }
                placed = true;
            }
        }
        return placed;
    }

    /**
     * The column's ground: the top replaceable block within a few of the heightmap, in the biome, not under a fluid;
     * {@link Integer#MIN_VALUE} when the column is not this cover's. With {@code clear}, what stands on it goes.
     */
    private static int ground(WorldGenLevel level, GroundCoverConfig c, BlockPos.MutableBlockPos p, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        p.set(x, top, z);
        if (!level.getBiome(p).is(c.biome())) {
            return Integer.MIN_VALUE;
        }
        for (int k = 0; k <= SEEK; k++, p.setY(--top)) {
            BlockState s = level.getBlockState(p);
            if (!level.getFluidState(p).isEmpty()) {
                return Integer.MIN_VALUE;
            }
            if (s.is(c.replaceable())) {
                return top;
            }
            if (s.blocksMotion()) {
                return Integer.MIN_VALUE;
            }
            if (c.clear()) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        return Integer.MIN_VALUE;
    }

    private static void replace(WorldGenLevel level, GroundCoverConfig c, BlockPos p, BlockStateProvider provider,
                                RandomSource random) {
        if (level.getBlockState(p).is(c.replaceable())) {
            level.setBlock(p, provider.getState(random, p), 2);
        }
    }

    /** The share of four points {@link #EDGE} blocks out that are still the biome, so dunes taper at its edge. */
    private static double edgeFade(WorldGenLevel level, GroundCoverConfig c, int x, int y, int z) {
        int in = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        int[][] offsets = {{EDGE, 0}, {-EDGE, 0}, {0, EDGE}, {0, -EDGE}};
        for (int[] o : offsets) {
            if (level.getBiome(q.set(x + o[0], y, z + o[1])).is(c.biome())) {
                in++;
            }
        }
        return in / 4.0;
    }

    /** Dune height in blocks: sine ridges across a south-west wind, warped, swelling over long distances. */
    static double duneHeight(Noise n, int max, int x, int z) {
        double swell = (n.swell().getValue(x / 160.0, z / 160.0) + 1) / 2;
        double phase = (x * 0.83 + z * 0.56) / (max + 2.0) + n.warp().getValue(x / 70.0, z / 70.0) * 2.2;
        double ridge = Math.pow((Math.sin(phase) + 1) / 2, 2.2);
        return max * ridge * (0.35 + 0.65 * swell);
    }

    private static Noise noise(long seed) {
        Noise n = noise;
        if (n == null || n.seed() != seed) {
            LegacyRandomSource r = new LegacyRandomSource(seed ^ 0x6C0E3A1L);
            n = new Noise(seed, new SimplexNoise(r), new SimplexNoise(r), new SimplexNoise(r));
            noise = n;
        }
        return n;
    }
}
