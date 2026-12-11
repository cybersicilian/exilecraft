package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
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
 */
public final class SourGroundFeature extends Feature<NoneFeatureConfiguration> {
    static final int DEPTH = 4;

    public SourGroundFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean placed = false;
        int ox = ctx.origin().getX() & ~15, oz = ctx.origin().getZ() & ~15;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int x = ox + i, z = oz + j;
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                p.set(x, top, z);
                if (!level.getBiome(p).is(FrontierBiomes.DISSONANCE)) continue;
                // Down through a tree's crown and trunk to the ground under it.
                p.setY(top - 1);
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
                boolean soured = false;
                for (int d = 1; d <= DEPTH; d++) {
                    p.setY(top - d);
                    Block sour = level.getBlockState(p).getBlockHolder().getData(SourGround.SOURS_TO);
                    if (sour == null) break;
                    level.setBlock(p, sour.defaultBlockState(), 2);
                    placed = true;
                    soured = true;
                }
                if (soured && ctx.random().nextInt(96) == 0) {
                    p.setY(top);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, SourGround.SHARDGLASS_CLUSTER.get().defaultBlockState()
                                .setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING, net.minecraft.core.Direction.UP), 2);
                    }
                }
            }
        }
        return placed;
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
