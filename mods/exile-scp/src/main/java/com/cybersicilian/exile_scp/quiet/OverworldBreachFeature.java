package com.cybersicilian.exile_scp.quiet;

import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbBushBlock;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Places a two-high breach column in the overworld and scatters a few ripe glowbulb plants onto nearby soil within four
 * blocks (#3359).
 */
public class OverworldBreachFeature extends Feature<NoneFeatureConfiguration> {
    static final int SPREAD = 4, VERTICAL_SPREAD = 2, MIN_BULBS = 3, EXTRA_BULBS = 4;

    public OverworldBreachFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        if (!level.getBlockState(origin).isAir() || !level.getBlockState(origin.above()).isAir()) return false;
        BlockState breach = ScpRegistry.BREACH.get().defaultBlockState();
        level.setBlock(origin, breach, Block.UPDATE_CLIENTS);
        level.setBlock(origin.above(), breach, Block.UPDATE_CLIENTS);
        scatterGlowbulbs(level, origin, ctx.random());
        return true;
    }

    /** Scatters 3 to 6 ripe glowbulb plants on soil with open air within 4 horizontal blocks of {@code center}. */
    public static int scatterGlowbulbs(WorldGenLevel level, BlockPos center, RandomSource random) {
        BlockState ripe = ScpRegistry.GLOWBULB_BUSH.get().defaultBlockState().setValue(GlowbulbBushBlock.AGE, 3);
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -SPREAD; dx <= SPREAD; dx++) {
            for (int dz = -SPREAD; dz <= SPREAD; dz++) {
                if ((dx == 0 && dz == 0) || dx * dx + dz * dz > SPREAD * SPREAD) continue;
                for (int dy = VERTICAL_SPREAD; dy >= -VERTICAL_SPREAD; dy--) {
                    BlockPos at = center.offset(dx, dy, dz);
                    if (level.getBlockState(at).isAir() && ripe.canSurvive(level, at)) {
                        spots.add(at);
                        break;
                    }
                }
            }
        }
        int goal = Math.min(spots.size(), MIN_BULBS + random.nextInt(EXTRA_BULBS));
        for (int i = 0; i < goal; i++) {
            int j = i + random.nextInt(spots.size() - i);
            BlockPos chosen = spots.get(j);
            spots.set(j, spots.get(i));
            level.setBlock(chosen, ripe, Block.UPDATE_CLIENTS);
        }
        return goal;
    }
}
