package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A heart hollow (docs/bosses/03-splinter-matriarch.md § The hollow, #3003): a terraced bowl of sour stone sunk into the
 * Dissonance, its rim {@value #RIM} blocks across, its floor 19 across and {@value #DEEP} deep, with three terraces 2
 * blocks wide at +4, +8 and +12 above the floor, and a grown Discord Heart at the floor's centre. The third heart broken
 * calls the Splinter Matriarch to its hollow ({@link HeartCall}); her web strings across the bowl.
 *
 * <p>Placed on the surface by its placed feature (rare, in the biome); the bowl reaches {@value #RIM}/2 blocks round the
 * origin, inside the three-by-three chunks a feature may write. It is skipped where the origin is under water.
 */
public final class HeartHollowFeature extends Feature<NoneFeatureConfiguration> {
    static final int RIM = 31, DEEP = 14;
    /** Outer radius of the floor and of each terrace, and their heights above the floor. */
    private static final double[] RADII = {9.5, 11.5, 13.5, 15.5};
    private static final int[] RISE = {0, 4, 8, 12};
    /** Sour stone laid under each step, deep enough to face the step's wall. */
    private static final int LINING = 4;

    public HeartHollowFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        if (!level.getBiome(o).is(FrontierBiomes.DISSONANCE) || !level.getFluidState(o).isEmpty()
                || !level.getFluidState(o.below()).isEmpty()) return false;
        int floor = o.getY() - 1 - DEEP;
        if (floor - LINING <= level.getMinBuildHeight()) return false;
        BlockState stone = SourGround.SOUR_STONE.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int reach = (int) Math.ceil(RADII[RADII.length - 1]);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int step = step(Math.sqrt(dx * dx + dz * dz));
                if (step < 0) continue;
                int x = o.getX() + dx, z = o.getZ() + dz;
                int ground = floor + RISE[step];
                int top = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), o.getY());
                for (int y = ground + 1; y <= top; y++) level.setBlock(p.set(x, y, z), air, 2);
                for (int y = ground - LINING + 1; y <= ground; y++) level.setBlock(p.set(x, y, z), stone, 2);
                if ((dx != 0 || dz != 0) && ctx.random().nextInt(32) == 0) {
                    level.setBlock(p.set(x, ground + 1, z), SourGround.SHARDGLASS_CLUSTER.get().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING, net.minecraft.core.Direction.UP), 2);
                }
            }
        }
        level.setBlock(p.set(o.getX(), floor + 1, o.getZ()), DiscordHearts.DISCORD_HEART.get().defaultBlockState(), 2);
        return true;
    }

    /** Which step (0 the floor, 1 to 3 the terraces) lies at this distance from the centre, or -1 past the rim. */
    static int step(double r) {
        for (int i = 0; i < RADII.length; i++) if (r <= RADII[i]) return i;
        return -1;
    }
}
