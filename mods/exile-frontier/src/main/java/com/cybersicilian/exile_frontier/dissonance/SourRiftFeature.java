package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A sour rift (the Dissonance's look pass; Terraria's world evil splits the land into chasms, and so does ours): a
 * crooked crack in the ground up to {@value #MAX_HALF_LENGTH} blocks either side of the chunk's middle, at most
 * {@value #MAX_HALF_WIDTH} blocks either side of its line and {@value #MIN_DEEP} to {@value #MAX_DEEP} blocks deep at
 * its middle, tapering to nothing at both ends. Its walls are lined with sour stone and studded with shardglass
 * clusters that light the way down, and its floor breathes through swell vents ({@link SwellVentBlock}), the way back
 * up. Its floor is not the end: where a cave lies under it, a {@link SourThroat} drops from the rift's deepest point
 * into that cave, its lining running from sour stone to the chasms' blood-ruby vein on the way down (Ian, 2026-12-14:
 * "chasms that don't connect to lower levels"). It never cuts under water (a column with water over it is left whole) and keeps above the deep stone.
 *
 * <p>Centred on the middle of the origin's chunk so it can reach 23 blocks either way and still stay inside the three
 * by three chunks a feature may write. Placed after the sour ground in the last step, so it lines its own walls.
 */
public final class SourRiftFeature extends Feature<NoneFeatureConfiguration> {
    static final int MAX_HALF_LENGTH = 20, MAX_HALF_WIDTH = 3, MIN_DEEP = 14, MAX_DEEP = 26;
    /** Lowest a rift's floor may reach. */
    static final int FLOOR_MIN = 8;
    /** How far under its floor a rift looks for a cave to open into. */
    static final int THROAT_REACH = 56;

    public SourRiftFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        int cx = (ctx.origin().getX() & ~15) + 8, cz = (ctx.origin().getZ() & ~15) + 8;
        int cy = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz);
        if (!level.getBiome(new BlockPos(cx, cy, cz)).is(FrontierBiomes.DISSONANCE)) return false;
        int half = Mth.nextInt(r, 12, MAX_HALF_LENGTH);
        double width = 1.6 + r.nextDouble() * (MAX_HALF_WIDTH - 1.6);
        int deep = Mth.nextInt(r, MIN_DEEP, MAX_DEEP);
        double angle = r.nextDouble() * Math.PI;
        double ax = Math.cos(angle), az = Math.sin(angle);     // along the rift
        double nx = -az, nz = ax;                              // across it
        double wobble = r.nextDouble() * Mth.TWO_PI, bend = 1.0 + r.nextDouble() * 1.5;
        BlockState stone = SourGround.SOUR_STONE.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // First pass: walk the line half a block at a time and mark, for each column, its surface as it was and the
        // lowest floor any cross-section asks of it (a column may lie under several), or that it is a wall.
        java.util.Map<Long, int[]> cols = new java.util.HashMap<>();  // {surface, floor or MAX for a wall}
        java.util.List<BlockPos> ventAt = new java.util.ArrayList<>();
        for (double t = -half; t <= half; t += 0.5) {
            double along = t / half;
            double taper = Math.sqrt(Math.max(0, 1 - along * along));
            double hw = width * taper + 0.4;
            double side = Math.sin(wobble + t * 0.18) * bend;  // the crack's crook
            double lx = cx + ax * t + nx * side, lz = cz + az * t + nz * side;
            int depth = (int) Math.round(deep * taper);
            if (depth < 2) continue;
            for (double s = -hw - 1; s <= hw + 1; s += 0.5) {
                int x = Mth.floor(lx + nx * s), z = Mth.floor(lz + nz * s);
                int[] c = cols.computeIfAbsent(BlockPos.asLong(x, 0, z),
                        k -> new int[] {level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), Integer.MAX_VALUE});
                if (Math.abs(s) > hw) continue;
                double edge = Math.abs(s) / hw;           // 0 on the line, 1 at the lip
                int floor = Math.max(level.getMinBuildHeight() + FLOOR_MIN,
                        c[0] - 1 - (int) Math.round(depth * Math.max(0, 1 - edge * edge)));
                c[1] = Math.min(c[1], floor);
            }
            if (Math.abs(along) < 0.6 && r.nextInt(14) == 0 && ventAt.size() < 3) {
                ventAt.add(new BlockPos(Mth.floor(lx), 0, Mth.floor(lz)));
            }
        }
        // Second pass: cut the marked columns and line the walls round them.
        boolean cut = false;
        var opened = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (var e : cols.entrySet()) {
            int x = BlockPos.getX(e.getKey()), z = BlockPos.getZ(e.getKey());
            int top = e.getValue()[0], floor = e.getValue()[1];
            p.set(x, top, z);
            if (!level.getFluidState(p).isEmpty() || !level.getFluidState(p.below()).isEmpty()) continue;
            if (floor == Integer.MAX_VALUE || floor >= top - 1) continue;
            for (int y = top + 4; y > floor; y--) {  // the cut, and any snag or spire standing in it
                p.setY(y);
                if (!level.getBlockState(p).isAir() && level.getFluidState(p).isEmpty()) {
                    level.setBlock(p, air, 2);
                    cut = true;
                    opened.add(e.getKey().longValue());
                }
            }
            for (int y = floor; y >= floor - 2; y--) {
                p.setY(y);
                if (y == floor || level.getBlockState(p).isSolid()) level.setBlock(p, stone, 2);
            }
            // Line the four neighbours' faces that now look into the cut.
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int wx = x + d.getStepX(), wz = z + d.getStepZ();
                int[] w = cols.get(BlockPos.asLong(wx, 0, wz));
                if (w != null && w[1] != Integer.MAX_VALUE) continue;  // the neighbour is cut too
                for (int y = top - 1; y > floor; y--) {
                    p.set(wx, y, wz);
                    BlockState ws = level.getBlockState(p);
                    if (ws.isSolid() && !ws.is(stone.getBlock()) && !ws.hasBlockEntity()) level.setBlock(p, stone, 2);
                }
            }
        }
        if (cut) {
            // The way on down, from the deepest column on the line's middle.
            double side0 = Math.sin(wobble) * bend;
            int mx = Mth.floor(cx + nx * side0), mz = Mth.floor(cz + nz * side0);
            int[] mid = cols.get(BlockPos.asLong(mx, 0, mz));
            if (mid != null && opened.contains(BlockPos.asLong(mx, 0, mz))) {
                BlockState vein = SourVeins.SOUR_VEIN.get().defaultBlockState();
                BoundingBox box = new BoundingBox(cx - 9, level.getMinBuildHeight() + 1, cz - 9, cx + 9, mid[0], cz + 9);
                SourThroat.open(level, box, mx, mid[1] + 1, mz, -2, THROAT_REACH, r.nextLong(),
                        (x, y, z) -> {
                            int[] column = cols.get(BlockPos.asLong(x, 0, z));
                            return column != null && y > column[1] && y <= column[0] + 4;
                        },
                        (x, y, z, down) -> down * 2.2 - 0.5 > (Math.floorMod(Mth.getSeed(x, y, z) >> 8, 100)) / 100.0
                                ? vein : stone);
            }
        }
        for (BlockPos v : ventAt) {
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, v.getX(), v.getZ()) - 1;
            p.set(v.getX(), top, v.getZ());
            if (level.getBlockState(p).is(stone.getBlock()) && level.getBlockState(p.above()).isAir()) {
                Block vent = SourWilds.SWELL_VENT.get();
                level.setBlock(p, vent.defaultBlockState(), 2);
                level.scheduleTick(p.immutable(), vent, SwellVentBlock.rest(r));
            }
        }
        if (!cut) return false;
        // Clusters on the walls and floor, so the rift glitters going down.
        for (int i = 0; i < 70; i++) {
            double t = (r.nextDouble() * 2 - 1) * half * 0.9;
            double side = Math.sin(wobble + t * 0.18) * bend;
            int x = Mth.floor(cx + ax * t + nx * side + (r.nextDouble() - 0.5) * 2 * width);
            int z = Mth.floor(cz + az * t + nz * side + (r.nextDouble() - 0.5) * 2 * width);
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            int y = top + r.nextInt(Math.max(1, deep / 2));
            BlockPos at = new BlockPos(x, Math.min(y, top + deep), z);
            if (!level.getBlockState(at).isAir()) at = new BlockPos(x, top, z);
            for (Direction d : Direction.values()) {
                if (d == Direction.DOWN) continue;
                if (ShardglassSpireFeature.cluster(level, at, d)) break;
            }
        }
        return true;
    }
}
