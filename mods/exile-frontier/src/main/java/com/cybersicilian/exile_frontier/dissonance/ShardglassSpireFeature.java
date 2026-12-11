package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A clutch of shardglass spires (the Dissonance's look pass; docs/music.md U02 "chiming spires"): one to four leaning
 * blades of sour shardglass, the tallest {@value #MIN_TALL} to {@value #MAX_TALL} blocks, thick at the root and drawn
 * to a point, all leaning out from one root like a crystal growing out of rock. Their feet sit in a collar of sour
 * stone; blades of cluster crowd round the roots and tip each spire. Placed on the surface by its placed feature; it
 * stays within {@value #REACH} blocks of the origin, inside the chunks a feature may write.
 */
public final class ShardglassSpireFeature extends Feature<NoneFeatureConfiguration> {
    static final int MIN_TALL = 6, MAX_TALL = 16, REACH = 12;

    public ShardglassSpireFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        if (!level.getBiome(o).is(FrontierBiomes.DISSONANCE) || !level.getFluidState(o).isEmpty()
                || !level.getFluidState(o.below()).isEmpty() || !level.getBlockState(o.below()).isSolid()) return false;
        BlockState glass = SourWilds.SOUR_SHARDGLASS.get().defaultBlockState();
        BlockState stone = SourGround.SOUR_STONE.get().defaultBlockState();
        // The collar: a rough disc of sour stone the spires rise out of.
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 9 + r.nextInt(3)) continue;
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, o.getX() + dx, o.getZ() + dz) - 1;
                for (int y = top - 2; y <= top; y++) {
                    p.set(o.getX() + dx, y, o.getZ() + dz);
                    if (level.getBlockState(p).isSolid()) level.setBlock(p, stone, 2);
                }
            }
        }
        int blades = 1 + r.nextInt(4);
        float spin = r.nextFloat() * Mth.TWO_PI;
        for (int b = 0; b < blades; b++) {
            int tall = b == 0 ? Mth.nextInt(r, MIN_TALL + 4, MAX_TALL) : Mth.nextInt(r, MIN_TALL - 2, MIN_TALL + 4);
            double radius = b == 0 ? 1.6 + r.nextDouble() * 0.6 : 0.9 + r.nextDouble() * 0.5;
            // Each blade leans away from the root, the main one least; the others fan round it.
            double lean = b == 0 ? r.nextDouble() * 0.15 : 0.22 + r.nextDouble() * 0.18;
            double angle = spin + b * (Mth.TWO_PI / blades) + (r.nextDouble() - 0.5) * 0.6;
            double lx = Math.cos(angle) * lean, lz = Math.sin(angle) * lean;
            double bx = o.getX() + 0.5 + Math.cos(angle) * (b == 0 ? 0 : 1.2), bz = o.getZ() + 0.5 + Math.sin(angle) * (b == 0 ? 0 : 1.2);
            int base = o.getY() - 2;
            BlockPos tip = null;
            for (int y = 0; y <= tall; y++) {
                double cx = bx + lx * y, cz = bz + lz * y;
                double rr = radius * (1.0 - (double) y / (tall + 1)) + 0.35;
                int reach = (int) Math.ceil(rr);
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        int x = Mth.floor(cx) + dx, z = Mth.floor(cz) + dz;
                        double ex = x + 0.5 - cx, ez = z + 0.5 - cz;
                        if (ex * ex + ez * ez > rr * rr) continue;
                        if (Math.abs(x - o.getX()) > REACH || Math.abs(z - o.getZ()) > REACH) continue;
                        p.set(x, base + y, z);
                        BlockState here = level.getBlockState(p);
                        if (!here.isAir() && !here.canBeReplaced() && !here.is(stone.getBlock())) continue;
                        level.setBlock(p, glass, 2);
                        tip = p.immutable();
                    }
                }
            }
            if (tip != null) cluster(level, tip.above(), Direction.UP);
        }
        // Blades of cluster crowd the roots.
        for (int i = 0; i < 10; i++) {
            int x = o.getX() + r.nextInt(9) - 4, z = o.getZ() + r.nextInt(9) - 4;
            cluster(level, new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), z), Direction.UP);
        }
        return true;
    }

    /** Sets a cluster at {@code at} facing {@code facing}, if the spot is open and the block behind it is solid. */
    static boolean cluster(WorldGenLevel level, BlockPos at, Direction facing) {
        BlockState here = level.getBlockState(at);
        if (!(here.isAir() || here.canBeReplaced()) || !here.getFluidState().isEmpty()) return false;
        if (!level.getBlockState(at.relative(facing.getOpposite())).isFaceSturdy(level, at.relative(facing.getOpposite()), facing))
            return false;
        level.setBlock(at, SourGround.SHARDGLASS_CLUSTER.get().defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, facing), 2);
        return true;
    }
}
