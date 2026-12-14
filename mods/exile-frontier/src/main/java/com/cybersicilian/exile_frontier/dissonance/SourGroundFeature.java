package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The Dissonance's ground (#3003): in every column of the chunk that lies in the Dissonance, the small plants go and the
 * top {@link #DEPTH} blocks of soil and stone turn to their sour forms (the {@link SourGround#SOURS_TO} data map, the
 * same table the spread reads). Trees stand on, withered by nothing but the colour round them. Placed with no placement
 * modifiers in the last step, like the Scintillant Sands' dunes, so it runs for every chunk and checks each column
 * itself, and the biome needs no surface rule. The biome's edge is where the front starts to creep.
 *
 * <p>One place, not a purple skin (Ian, 2026-12-14: "ugly and disjointed"). Three things make it read whole:
 * <ul>
 *   <li><b>A feathered edge.</b> The biome's border is a staircase of four-block cells, and the sour ground used to
 *       stop on it like a carpet. Now a column sours by how much of the ground round it is the Dissonance
 *       ({@link #hold}), against a blotchy noise, so the front reaches out in tongues and leaves islands of healthy
 *       ground a few blocks inside: it looks like something that is spreading, which it is.</li>
 *   <li><b>No bare rock under the skin.</b> A ravine or cave mouth used to show plain stone four blocks down. Every
 *       face that looks into open air within {@link #REACH} blocks of the surface sours too, thinning toward the
 *       bottom, so the walls of every hole in the Dissonance are the Dissonance's.</li>
 *   <li><b>Ground with a grain.</b> The turf is no longer one sheet: broad patches wear through to bare sour soil,
 *       and scabs of sour stone break the surface, where the shardglass clusters crowd. The spires and glassed trees
 *       then stand on ground that already varies.</li>
 * </ul>
 */
public final class SourGroundFeature extends Feature<NoneFeatureConfiguration> {
    static final int DEPTH = 4;
    /** How far under the surface an open face still sours, and where that starts to thin. */
    static final int REACH = 30, THIN_FROM = 16;
    /** The ring of points a column's {@link #hold} is read from: itself and eight more about seven blocks out. */
    private static final int[][] RING = {{0, 0}, {7, 0}, {-7, 0}, {0, 7}, {0, -7}, {5, 5}, {5, -5}, {-5, 5}, {-5, -5}};

    public SourGroundFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        Map<Long, Boolean> biomes = new HashMap<>();
        Block turf = SourGround.SOUR_TURF.get(), soil = SourGround.SOUR_SOIL.get(), stone = SourGround.SOUR_STONE.get();
        boolean placed = false;
        int ox = ctx.origin().getX() & ~15, oz = ctx.origin().getZ() & ~15;
        int bottom = level.getMinBuildHeight() + 2;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int x = ox + i, z = oz + j;
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                double hold = hold(level, biomes, x, top, z);
                if (hold <= 0 || (hold < 1 && noise(x, z, 3.5, 11) >= hold)) continue;
                // Down through a tree's crown and trunk to the ground under it.
                p.set(x, top - 1, z);
                while (top > level.getMinBuildHeight() + DEPTH && canopy(level.getBlockState(p))) {
                    top--;
                    p.setY(top - 1);
                }
                p.setY(top);
                if (!level.getFluidState(p).isEmpty()) continue; // under water the ground stays as it is
                for (BlockState s = level.getBlockState(p); plant(s);
                        s = level.getBlockState(p)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2); // grass, flowers, both halves of a tall plant
                    p.move(0, 1, 0);
                }
                // The grain of the ground: scabs of stone, patches worn to soil. Only well inside, so the edge stays turf.
                double grain = hold >= 1 ? noise(x, z, 9.0, 23) : 0.5;
                boolean scab = grain > 0.70, worn = grain < 0.27;
                boolean soured = false;
                for (int d = 1; d <= DEPTH; d++) {
                    p.setY(top - d);
                    Block sour = level.getBlockState(p).getBlockHolder().getData(SourGround.SOURS_TO);
                    if (sour == null) break;
                    if (scab && (sour == turf || sour == soil)) sour = stone;
                    else if (worn && sour == turf) sour = soil;
                    level.setBlock(p, sour.defaultBlockState(), 2);
                    placed = true;
                    soured = true;
                }
                if (soured && ctx.random().nextInt(scab ? 20 : 96) == 0) {
                    p.setY(top);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, SourGround.SHARDGLASS_CLUSTER.get().defaultBlockState()
                                .setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING, net.minecraft.core.Direction.UP), 2);
                    }
                }
                // Under the skin: whatever looks into a ravine, an overhang or a cave mouth sours as well.
                boolean airAbove = false;
                for (int d = DEPTH + 1; d <= REACH && top - d > bottom; d++) {
                    int y = top - d;
                    BlockState here = level.getBlockState(p.set(x, y, z));
                    if (here.isAir()) {
                        airAbove = true;
                        continue;
                    }
                    Block sour = here.getBlockHolder().getData(SourGround.SOURS_TO);
                    boolean open = airAbove;
                    airAbove = false;
                    if (sour == null) continue;
                    if (!open) {
                        open = level.getBlockState(q.set(x, y - 1, z)).isAir()
                                || level.getBlockState(q.set(x + 1, y, z)).isAir()
                                || level.getBlockState(q.set(x - 1, y, z)).isAir()
                                || level.getBlockState(q.set(x, y, z + 1)).isAir()
                                || level.getBlockState(q.set(x, y, z - 1)).isAir();
                    }
                    if (!open) continue;
                    if (d > THIN_FROM && unit(x, y, z) > (REACH - d) / (double) (REACH - THIN_FROM)) continue;
                    level.setBlock(p, (sour == turf ? soil : sour).defaultBlockState(), 2);
                    placed = true;
                }
            }
        }
        return placed;
    }

    /**
     * How firmly the Dissonance holds this column, 0 to 1: the share of {@link #RING} that lies in the biome, stretched
     * so that a column well inside gives 1, one on a straight border about a half, and one well outside 0. Biomes are
     * read once per four-block cell.
     */
    private static double hold(WorldGenLevel level, Map<Long, Boolean> biomes, int x, int y, int z) {
        int in = 0;
        for (int[] o : RING) {
            int qx = (x + o[0]) >> 2, qz = (z + o[1]) >> 2;
            if (biomes.computeIfAbsent(ChunkPos.asLong(qx, qz),
                    k -> level.getBiome(new BlockPos((qx << 2) + 2, y, (qz << 2) + 2)).is(FrontierBiomes.DISSONANCE))) in++;
        }
        return Mth.clamp((in / (double) RING.length - 0.25) / 0.5, 0, 1);
    }

    /** A number in [0, 1) fixed for this block. */
    private static double unit(int x, int y, int z) {
        return (Mth.getSeed(x, y, z) >> 8 & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Smooth blotchy noise in [0, 1) over the ground, {@code scale} blocks to a blotch. */
    private static double noise(int x, int z, double scale, int salt) {
        double fx = x / scale, fz = z / scale;
        int ix = Mth.floor(fx), iz = Mth.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        return Mth.lerp(tz, Mth.lerp(tx, unit(ix, salt, iz), unit(ix + 1, salt, iz)),
                Mth.lerp(tx, unit(ix, salt, iz + 1), unit(ix + 1, salt, iz + 1)));
    }

    /** Small plants the sour ground clears: grass, ferns, flowers (sparing keystone herbs like Gravebell, #3296). */
    private static boolean plant(BlockState s) {
        if (s.getBlock() instanceof com.cybersicilian.exile_core.alchemy.KeystoneHerbBlock) return false;
        return !s.isAir() && s.getFluidState().isEmpty() && (s.canBeReplaced() || s.is(BlockTags.FLOWERS));
    }

    private static boolean canopy(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS);
    }
}
