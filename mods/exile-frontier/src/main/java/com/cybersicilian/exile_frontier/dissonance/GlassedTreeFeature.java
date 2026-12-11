package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A glassed tree (the Dissonance's look pass): one of the old dark forest's trees, caught by the sour hum and turned to
 * shardglass from the crown down. The stump is still wood, a block or two of bare dark oak; above it the trunk is
 * cloudy lilac crystal, and its {@value #MIN_LIMBS} to {@value #MAX_LIMBS} limbs climb out and up on the slant and end in
 * clusters instead of leaves, with more clusters budding on the trunk. It glows faintly at night and hums when you
 * pass (the clusters, {@link ShardglassClusterBlock}). Placed on the surface by its placed feature, in the biome only.
 */
public final class GlassedTreeFeature extends Feature<NoneFeatureConfiguration> {
    static final int MIN_LIMBS = 2, MAX_LIMBS = 5;

    public GlassedTreeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        if (!level.getBiome(o).is(FrontierBiomes.DISSONANCE) || !level.getFluidState(o).isEmpty()
                || !level.getBlockState(o.below()).isSolid() || !level.getBlockState(o).canBeReplaced()) return false;
        BlockState glass = SourWilds.SOUR_SHARDGLASS.get().defaultBlockState();
        BlockState stump = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        int tall = Mth.nextInt(r, 6, 11);
        int wood = 1 + r.nextInt(2);
        boolean thick = tall >= 9 && r.nextInt(3) == 0;
        for (int y = 0; y < tall; y++) {
            BlockState s = y < wood || (y == wood && r.nextBoolean()) ? stump : glass;
            set(level, o.above(y), s);
            if (thick && y < tall - 3) {
                set(level, o.offset(1, y, 0), s);
                set(level, o.offset(0, y, 1), s);
                set(level, o.offset(1, y, 1), s);
            }
        }
        ShardglassSpireFeature.cluster(level, o.above(tall), Direction.UP);
        int limbs = Mth.nextInt(r, MIN_LIMBS, MAX_LIMBS);
        float spin = r.nextFloat() * Mth.TWO_PI;
        for (int l = 0; l < limbs; l++) {
            double angle = spin + l * (Mth.TWO_PI / limbs) + (r.nextDouble() - 0.5) * 0.8;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            int from = Mth.nextInt(r, Math.max(wood + 2, tall / 2), tall - 1);
            int length = Mth.nextInt(r, 2, 4);
            double x = o.getX() + 0.5, y = o.getY() + from + 0.5, z = o.getZ() + 0.5;
            BlockPos end = null;
            for (int i = 1; i <= length * 2; i++) {
                x += dx * 0.5;
                z += dz * 0.5;
                y += 0.4;
                end = BlockPos.containing(x, y, z);
                set(level, end, glass);
            }
            if (end != null) {
                ShardglassSpireFeature.cluster(level, end.above(), Direction.UP);
                Direction side = Direction.fromYRot(Math.toDegrees(Math.atan2(-dx, dz)));
                ShardglassSpireFeature.cluster(level, end.relative(side), side);
            }
        }
        // Buds on the glass trunk.
        for (int i = 0; i < 4; i++) {
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(r);
            int y = Mth.nextInt(r, wood + 1, tall - 1);
            BlockPos at = o.above(y).relative(side, thick && (side == Direction.EAST || side == Direction.SOUTH) ? 2 : 1);
            ShardglassSpireFeature.cluster(level, at, side);
        }
        return true;
    }

    private static void set(WorldGenLevel level, BlockPos at, BlockState s) {
        BlockState here = level.getBlockState(at);
        if (here.isAir() || here.canBeReplaced()) level.setBlock(at, s, 2);
    }
}
