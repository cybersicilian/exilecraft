package com.cybersicilian.exile_wilderness.world;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

import java.util.Optional;

/**
 * Places a rich ore deposit and its surface tell (#1271, {@link DepositConfig}). The origin is the ground (the placed
 * feature's ocean-floor heightmap), so the tell sits on land or on the sea bed; the veins go in below it at the ore's
 * own depths, never within 8 blocks of the surface. Vanilla's ore feature places each vein, so the ore replaces only
 * its host rock, as it does elsewhere.
 */
public final class DepositFeature extends Feature<DepositConfig> {
    private static final int BELOW_SURFACE = 8;

    public DepositFeature() {
        super(DepositConfig.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<DepositConfig> ctx) {
        DepositConfig c = ctx.config();
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos ground = ctx.origin();
        int top = Math.min(c.maxY(), ground.getY() - BELOW_SURFACE);
        if (top < c.minY()) return false;
        int y = c.minY() + random.nextInt(top - c.minY() + 1);
        OreConfiguration ore = new OreConfiguration(c.targets(), c.size(), 0f);
        boolean placed = false;
        for (int v = c.veins().sample(random); v > 0; v--) {
            BlockPos at = new BlockPos(ground.getX() + offset(random, c.spread()), y + offset(random, 3),
                    ground.getZ() + offset(random, c.spread()));
            placed |= Feature.ORE.place(new FeaturePlaceContext<>(Optional.empty(), level, ctx.chunkGenerator(), random, at, ore));
        }
        if (placed) tell(level, random, ground, c);
        return placed;
    }

    /** A boulder sunk one block into the ground: host rock with the ore showing through. */
    private static void tell(WorldGenLevel level, RandomSource random, BlockPos ground, DepositConfig c) {
        int r = c.tellRadius();
        BlockPos centre = ground.above(r - 1);
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
            if (p.getY() < ground.getY() - 1 || p.distSqr(centre) > r * r + 0.5 + random.nextFloat()) continue;
            BlockState here = level.getBlockState(p);
            boolean sunk = p.getY() < ground.getY();
            if (here.hasBlockEntity() || here.is(BlockTags.FEATURES_CANNOT_REPLACE)) continue;
            if (!sunk && !here.canBeReplaced()) continue;
            level.setBlock(p, c.tell().getState(random, p), 2);
        }
    }

    private static int offset(RandomSource random, int spread) {
        return spread == 0 ? 0 : random.nextInt(2 * spread + 1) - spread;
    }
}
