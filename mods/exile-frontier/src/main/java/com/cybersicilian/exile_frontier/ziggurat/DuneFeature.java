package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The Scintillant Sands' ground (docs/ziggurat.md): in every column of the chunk that lies in the Sands, the top turns
 * to scintillant sand over sandstone, plants go, and sand heaps into dune ridges up to seven blocks high that run
 * across the wind, swell and fade toward the biome's edge. Placed with no placement modifiers in the last step, like
 * vanilla's freezing, so it runs for every chunk near the biome and checks each column itself; that also means the
 * biome needs no surface rule.
 */
public final class DuneFeature extends Feature<NoneFeatureConfiguration> {
    static final int MAX_DUNE = 7;
    private static final int SAND_DEPTH = 3, SANDSTONE_DEPTH = 3, EDGE = 12;
    private static volatile Noise noise;

    private record Noise(long seed, SimplexNoise swell, SimplexNoise warp) {
    }

    public DuneFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        Noise n = noise(level.getSeed());
        BlockState sand = ZigguratRegistry.SCINTILLANT_SAND.get().defaultBlockState();
        BlockState stone = Blocks.SANDSTONE.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean placed = false;
        int ox = ctx.origin().getX() & ~15, oz = ctx.origin().getZ() & ~15;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int x = ox + i, z = oz + j;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                p.set(x, top, z);
                if (!inSands(level, p)) {
                    continue;
                }
                // Clear plants and snow down to the ground; leave water alone.
                while (top > level.getMinBuildHeight() && !level.getBlockState(p).isSolid()) {
                    if (!level.getFluidState(p).isEmpty()) {
                        top = Integer.MIN_VALUE;
                        break;
                    }
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    p.setY(--top);
                }
                if (top == Integer.MIN_VALUE) {
                    continue;
                }
                for (int d = 0; d < SAND_DEPTH + SANDSTONE_DEPTH; d++) {
                    p.setY(top - d);
                    if (isGround(level.getBlockState(p))) {
                        level.setBlock(p, d < SAND_DEPTH ? sand : stone, 2);
                    }
                }
                int h = (int) Math.round(duneHeight(n, x, z) * edgeFade(level, x, top, z));
                for (int k = 1; k <= h; k++) {
                    p.set(x, top + k, z);
                    level.setBlock(p, sand, 2);
                }
                placed = true;
            }
        }
        return placed;
    }

    private static boolean inSands(WorldGenLevel level, BlockPos p) {
        return level.getBiome(p).is(FrontierBiomes.SCINTILLANT_SANDS);
    }

    /** Natural ground the sand replaces: soil, sand, gravel and the overworld's stones, never a built block. */
    private static boolean isGround(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.SANDSTONE) || s.is(Blocks.CLAY) || s.is(Blocks.SNOW_BLOCK);
    }

    /** The share of four points 12 blocks out that are still Sands, so dunes taper to nothing at the edge. */
    private static double edgeFade(WorldGenLevel level, int x, int y, int z) {
        int in = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        int[][] offsets = {{EDGE, 0}, {-EDGE, 0}, {0, EDGE}, {0, -EDGE}};
        for (int[] o : offsets) {
            q.set(x + o[0], y, z + o[1]);
            if (inSands(level, q)) {
                in++;
            }
        }
        return in / 4.0;
    }

    /** Dune height in blocks: sine ridges across a south-west wind, warped and swelling over long distances. */
    static double duneHeight(Noise n, int x, int z) {
        double swell = (n.swell().getValue(x / 160.0, z / 160.0) + 1) / 2;
        double phase = (x * 0.83 + z * 0.56) / 9.0 + n.warp().getValue(x / 70.0, z / 70.0) * 2.2;
        double ridge = Math.pow((Math.sin(phase) + 1) / 2, 2.2);
        return MAX_DUNE * ridge * (0.35 + 0.65 * swell);
    }

    private static Noise noise(long seed) {
        Noise n = noise;
        if (n == null || n.seed() != seed) {
            LegacyRandomSource r = new LegacyRandomSource(seed ^ 0x5C1A71L);
            n = new Noise(seed, new SimplexNoise(r), new SimplexNoise(r));
            noise = n;
        }
        return n;
    }
}
