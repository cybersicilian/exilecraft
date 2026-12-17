package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.WallPlan;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.RoadGrade;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.RampsCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

/**
 * A drawn road as the world shows it (D4, #2446): its line's centre columns, the ground under them, and
 * {@link RoadGrade}'s surface heights. The road gang paves column by column, across the road's width: ground above the
 * grade is cut (the spoil falls loose for the haulers), ground below is filled with cobblestone, and the surface is the
 * town roads' paving; every block laid takes a cobblestone from the stores. Where the grade climbs, Exile Ramps' units
 * from the stores' stairs take it up (two stairs a ramp); without them the step stays. A road paved end to end is
 * charted on the road network with a signpost at each end, so merchants and coaches use it. A cavern town's road is
 * paved on its chamber's floor (#2826): its ground is read down from a few blocks over the floor
 * ({@code LiveGround.roof}), not from the heightmap, which there is the surface above.
 */
final class Paving {
    /** Columns one job lays before the gang looks again. */
    static final int BATCH = 12;

    private Paving() {}

    /** One centre column of the line and the way the line runs there. */
    record Column(int x, int z, Direction forward) {}

    static List<Column> columns(Districts.District road) {
        List<int[]> pts = road.line();
        List<Column> out = new ArrayList<>();
        for (int i = 0; i + 1 < pts.size(); i++) {
            int[] a = pts.get(i), b = pts.get(i + 1);
            int dx = b[0] - a[0], dz = b[1] - a[1];
            Direction f = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? Direction.EAST : Direction.WEST) : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
            for (WallPlan.Column c : WallPlan.line(a[0], a[1], b[0], b[1])) {
                if (!out.isEmpty() && out.get(out.size() - 1).x() == c.x() && out.get(out.size() - 1).z() == c.z()) continue;
                out.add(new Column(c.x(), c.z(), f));
            }
        }
        return out;
    }

    /**
     * The surface block's y at a cell: the top block under any plants, and under a ramp laid on it; read from no higher
     * than {@code roof} (a cavern town's, #2826; {@link Integer#MAX_VALUE} on the surface).
     */
    static int ground(ServerLevel level, int x, int z, int roof) {
        BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
        if (p.getY() > roof) p = new BlockPos(x, roof, z);
        while (p.getY() > level.getMinBuildHeight() && (RampsCompat.isRamp(level.getBlockState(p)) || replaceable(level, p))) p = p.below();
        return p.getY();
    }

    private static boolean replaceable(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /** The cells across the road at a column. */
    static List<BlockPos> across(Column c, int width, int y) {
        int r = width / 2;
        Direction side = c.forward().getClockWise();
        List<BlockPos> out = new ArrayList<>();
        for (int w = -r; w <= r; w++) out.add(new BlockPos(c.x(), y, c.z()).relative(side, w));
        return out;
    }

    static Optional<DistrictJob> next(ServerLevel level, Districts.District road, BlockPos stores) {
        List<Column> cols = columns(road);
        if (cols.isEmpty()) return Optional.empty();
        int roof = com.cybersicilian.exile_command.role.growth.LiveGround.roof(level, new BlockPos(cols.get(0).x(), 0, cols.get(0).z()));
        int[] plan = road.plan();
        if (plan.length != cols.size()) {
            plan = plan(level, cols, roof);
            road.plan(plan);
            CommonsDistricts.changed(level);
        }
        RoadGrade.Cell[] cells = RoadGrade.cells(plan);
        List<Integer> todo = new ArrayList<>();
        for (int i = 0; i < cols.size() && todo.size() < BATCH; i++) if (!laid(level, cols.get(i), road.width(), cells[i], roof)) todo.add(i);
        if (todo.isEmpty()) {
            List<BlockPos> points = new ArrayList<>();
            for (int i = 0; i < cols.size(); i++) points.add(new BlockPos(cols.get(i).x(), cells[i].height() + 1, cols.get(i).z()));
            CommonsDistricts.chart(level, points);
            return Optional.empty();
        }
        return Optional.of(new Lay(cols, cells, todo, road.width(), stores, roof));
    }

    /** The heights to lay the road at, from the ground as it is; a road paved before plans were kept stays as it lies. */
    private static int[] plan(ServerLevel level, List<Column> cols, int roof) {
        int[] ground = new int[cols.size()];
        boolean paved = true;
        for (int i = 0; i < ground.length; i++) {
            Column c = cols.get(i);
            ground[i] = ground(level, c.x(), c.z(), roof);
            paved &= level.getBlockState(new BlockPos(c.x(), ground[i], c.z())).is(CommonsDistricts.roadSurface().getBlock());
        }
        return paved ? ground : RoadGrade.grade(ground);
    }

    /** A cell whose top is a container (the gang's crate stood on the road): left as it is. */
    static boolean kept(ServerLevel level, BlockPos cell, int roof) {
        BlockPos top = new BlockPos(cell.getX(), ground(level, cell.getX(), cell.getZ(), roof), cell.getZ());
        return level.getBlockEntity(top) != null;
    }

    /** Whether a column is paved at its grade, cleared above, with its ramp where it climbs. */
    static boolean laid(ServerLevel level, Column c, int width, RoadGrade.Cell cell, int roof) {
        BlockState surface = CommonsDistricts.roadSurface();
        for (BlockPos p : across(c, width, cell.height())) {
            if (kept(level, p, roof)) continue;
            if (!level.getBlockState(p).is(surface.getBlock())) return false;
            BlockState over = level.getBlockState(p.above());
            if (cell.ramp() && RampsCompat.loaded() ? !RampsCompat.isRamp(over) : !over.isAir() && !over.canBeReplaced()) return false;
        }
        return true;
    }

    /** A batch of columns, walked along the line. */
    static final class Lay extends DistrictJob {
        private final List<Column> cols;
        private final RoadGrade.Cell[] cells;
        private final List<Integer> todo;
        private final int width;
        private final BlockPos stores;
        /** The highest the ground is read from: a cavern town's, else no cap. */
        private final int roof;
        private int next;
        @Nullable private Block stairs;

        Lay(List<Column> cols, RoadGrade.Cell[] cells, List<Integer> todo, int width, BlockPos stores, int roof) {
            this.cols = cols;
            this.cells = cells;
            this.todo = todo;
            this.width = width;
            this.stores = stores;
            this.roof = roof;
        }

        @Override
        BlockPos at() {
            int i = todo.get(Math.min(next, todo.size() - 1));
            return new BlockPos(cols.get(i).x(), cells[i].height() + 1, cols.get(i).z());
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            while (next < todo.size()) {
                int i = todo.get(next++);
                if (lay(level, cols.get(i), cells[i], hand)) return next < todo.size() ? Stroke.MORE : Stroke.LAST;
            }
            return Stroke.NONE;
        }

        private boolean lay(ServerLevel level, Column c, RoadGrade.Cell cell, PathfinderMob hand) {
            boolean worked = false;
            BlockState surface = CommonsDistricts.roadSurface();
            for (BlockPos p : across(c, width, cell.height())) {
                if (kept(level, p, roof)) continue;
                int top = ground(level, p.getX(), p.getZ(), roof);
                for (int y = top; y > p.getY(); y--) {                     // cut down to the grade
                    level.destroyBlock(new BlockPos(p.getX(), y, p.getZ()), true, hand);
                    worked = true;
                }
                for (int y = Math.min(top, p.getY() - 1) + 1; y < p.getY(); y++) {   // fill up to it
                    if (!stone(level)) return worked;
                    level.setBlockAndUpdate(new BlockPos(p.getX(), y, p.getZ()), Blocks.COBBLESTONE.defaultBlockState());
                    worked = true;
                }
                if (!level.getBlockState(p).is(surface.getBlock())) {
                    if (!stone(level)) return worked;
                    level.setBlockAndUpdate(p, surface);
                    worked = true;
                }
                BlockPos over = p.above();
                if (!level.getBlockState(over).isAir() && level.getBlockState(over).canBeReplaced()) level.removeBlock(over, false);
                if (cell.ramp() && RampsCompat.loaded() && !RampsCompat.isRamp(level.getBlockState(over)) && level.getBlockState(over).isAir()) {
                    if (stairs == null || cell.part() % 2 == 0) {
                        ItemStack taken = CoreStores.take(level, stores, Hauler.STORES, s -> s.is(ItemTags.STAIRS), 1);
                        if (taken.getItem() instanceof BlockItem b) stairs = b.getBlock();
                        else if (stairs == null) continue;                // no stairs: the step stays
                    }
                    Direction downhill = cell.climb() > 0 ? c.forward().getOpposite() : c.forward();
                    RampsCompat.lay(level, over, downhill, cell.part(), stairs);
                    worked = true;
                }
            }
            return worked;
        }

        private boolean stone(ServerLevel level) {
            return !CoreStores.take(level, stores, Hauler.STORES, s -> s.is(Tags.Items.COBBLESTONES), 1).isEmpty();
        }
    }
}
