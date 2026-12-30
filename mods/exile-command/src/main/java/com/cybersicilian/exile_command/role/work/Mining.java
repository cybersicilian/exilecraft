package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.PitPlan;
import com.cybersicilian.exile_command.compat.RampsCompat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * An open pit as the world shows it (D1, #2443): {@link PitPlan}'s steps over the mine district's bounding rectangle,
 * top down, from the ground at its south-east corner (on the rim, never dug). Progress is read from the world, so nothing
 * is saved: a step is still to do while its block stands. A miner digs with the pick from the district's crate; what
 * is dug goes in the out crate or lies loose for the haulers. Water or lava opened beside a dug cell, and a void or
 * fluid under one, are sealed with cobblestone. Each ramp stretch is laid from two stairs out of the stores as Exile
 * Ramps' units, with a torch from the stores at every other stretch (every 8 cells); with no stairs (or no Ramps) the
 * stretch is left as the plain one-block step the benches already make. Blocks the pick can't break, unbreakable ones
 * and block entities (and anything a block entity stands on) are left. Keep the district's crate on the rim.
 */
public final class Mining {
    /** How deep a pit goes until the Districts tab has its depth peg (#2463): capped by the footprint's rings. */
    static final int DEPTH = 6;
    /** The depths a pit's peg steps through (#2466). */
    public static final int[] DEPTHS = {4, 6, 8, 12, 16, 24};

    /** The pit's depth: its peg's, else {@link #DEPTH}. */
    static int depth(Districts.District mine) {
        try {
            int d = Integer.parseInt(mine.peg());
            for (int ok : DEPTHS) if (ok == d) return d;
        } catch (NumberFormatException ignored) {
            // no peg: the default
        }
        return DEPTH;
    }
    /** Most steps one job takes before the miner looks again (a ramp stretch is never split). */
    static final int BATCH = 32;

    private Mining() {}

    /** The rectangle under a district's cells: {x0, z0, x1, z1}. */
    static int[] box(Districts.District d) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        d.cells.forEach((x, z) -> {
            b[0] = Math.min(b[0], x);
            b[1] = Math.min(b[1], z);
            b[2] = Math.max(b[2], x);
            b[3] = Math.max(b[3], z);
        });
        return b;
    }

    /**
     * The ground's top block (layer 0) of the pit over {@code box}: the rim's south-east corner, which the plan never
     * digs (the first ramp stretch runs from the north-west one). Keep it clear.
     */
    static int top(ServerLevel level, int[] box) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(box[2], 0, box[3])).getY() - 1;
    }

    static BlockPos pos(int top, PitPlan.Step s) {
        return new BlockPos(s.x(), top - s.layer(), s.z());
    }

    /** The next steps still to do, for a miner at {@code from}; empty when the pit is dug. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District mine, BlockPos stores) {
        return next(level, mine, stores, null);
    }

    static Optional<DistrictJob> next(ServerLevel level, Districts.District mine, BlockPos stores, @Nullable CrewSupply crew) {
        int[] box = box(mine);
        if (box[0] > box[2] || !level.hasChunk(box[2] >> 4, box[3] >> 4)) return Optional.empty();
        int top = top(level, box);
        boolean stairs = RampsCompat.loaded() && DistrictStock.stairs(level, stores);
        boolean fuelOnly = crew != null && !crew.stone().gather();
        if (fuelOnly && !crew.fuel()) return Optional.empty();
        List<PitPlan.Step> plan = crew != null && !stairs
                ? PitPlan.faces(box[0], box[1], box[2], box[3], depth(mine))
                : PitPlan.plan(box[0], box[1], box[2], box[3], depth(mine));
        Set<Long> rampCells = new HashSet<>();
        for (PitPlan.Step s : plan) if (s.ramp()) rampCells.add(pos(top, s).asLong());
        Set<Long> busy = DistrictHand.digging(mine);
        List<PitPlan.Step> todo = new ArrayList<>();
        for (PitPlan.Step s : plan) {
            BlockPos p = pos(top, s);
            if (!mine.cells.contains(s.x(), s.z()) || !level.hasChunkAt(p) || busy.contains(p.asLong())
                    || protectedGround(level, p)) continue;
            if (crew != null && (Prospecting.skip(level, mine, p) || !s.ramp() && !safeFace(level, p))) continue;
            if (fuelOnly && (s.ramp() || !level.getBlockState(p).is(net.minecraft.tags.BlockTags.COAL_ORES)
                    || !level.getBlockState(p.above()).isAir())) continue;
            boolean rampCell = rampCells.contains(p.asLong());
            if (rampCell && !stairs) continue;                       // a plain step for now
            if (s.ramp() ? RampsCompat.isRamp(level.getBlockState(p)) : !diggable(level, p)) continue;
            if (todo.size() >= BATCH && !(s.ramp() && s.part() > 0)) break;
            todo.add(s);
            if (fuelOnly) break;
        }
        return todo.isEmpty() ? Optional.empty() : Optional.of(new Pit(mine, top, todo, stores));
    }

    /** Count actual, dry stone under a marked pit. Never price an unloaded or oversized cut as free material. */
    public static int stone(ServerLevel level, Districts.District mine, int budget) {
        if (mine.paused() || budget <= 0) return 0;
        int[] box = box(mine);
        if (box[0] > box[2] || !level.hasChunk(box[2] >> 4, box[3] >> 4)
                || (long) (box[2] - box[0] + 1) * (box[3] - box[1] + 1) > 2048) return 0;
        int top = top(level, box), result = 0;
        for (var s : PitPlan.faces(box[0], box[1], box[2], box[3], depth(mine))) {
            if (--budget < 0) break;
            if (s.ramp() || !mine.cells.contains(s.x(), s.z())) continue;
            var p = pos(top, s);
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.STONE)
                    && !Prospecting.skip(level, mine, p) && safeFace(level, p) && !protectedGround(level, p)) result++;
        }
        return result;
    }

    /** How many of the pit's blocks are still to dig (its ground, for the unloaded yield, D10). */
    static long remaining(ServerLevel level, Districts.District mine) {
        int[] box = box(mine);
        if (box[0] > box[2] || !level.hasChunk(box[2] >> 4, box[3] >> 4)) return 0;
        int top = top(level, box);
        long n = 0;
        for (PitPlan.Step s : PitPlan.plan(box[0], box[1], box[2], box[3], depth(mine))) if (!s.ramp() && mine.cells.contains(s.x(), s.z()) && diggable(level, pos(top, s))) n++;
        return n;
    }

    private static boolean protectedGround(ServerLevel level, BlockPos p) {
        return net.neoforged.fml.ModList.get().isLoaded("exile_commons")
                && com.cybersicilian.exile_command.compat.CommonsBuilding.protectedGround(level, p);
    }

    /** An unbraced cut cannot open water, lava or a shaft. Leave the natural wall for a different face. */
    static boolean safeFace(ServerLevel level, BlockPos p) {
        if (!level.hasChunkAt(p) || !level.getFluidState(p).isEmpty()) return false;
        for (Direction d : Direction.values()) {
            var q = p.relative(d);
            if (!level.hasChunkAt(q) || !level.getFluidState(q).isEmpty()) return false;
            if (d == Direction.DOWN && level.getBlockState(q).canBeReplaced()) return false;
        }
        return true;
    }

    /** A block still to dig: standing, breakable, not a block entity nor under one. */
    static boolean diggable(ServerLevel level, BlockPos p) {
        if (!level.hasChunkAt(p)) return false;
        BlockState s = level.getBlockState(p);
        if (s.is(net.minecraft.tags.BlockTags.BEDS) || s.is(net.minecraft.tags.BlockTags.DOORS)
                || level.getBlockState(p.above()).is(net.minecraft.tags.BlockTags.BEDS)) return false;
        if (s.isAir() && level.getFluidState(p).isEmpty()) return false;
        if (s.getDestroySpeed(level, p) < 0 || level.getBlockEntity(p) != null || level.getBlockEntity(p.above()) != null) return false;
        return !RampsCompat.isRamp(s);
    }

    /** A pit's batch of steps, walked in order. */
    static final class Pit extends DistrictJob {
        private final Districts.District mine;
        private final int top;
        private final List<PitPlan.Step> steps;
        private final BlockPos stores;
        private int next;
        @Nullable private Block stairs;

        Pit(Districts.District mine, int top, List<PitPlan.Step> steps, BlockPos stores) {
            this.mine = mine;
            this.top = top;
            this.steps = steps;
            this.stores = stores;
        }

        void reserve(Set<Long> busy) {
            for (int i = next; i < steps.size(); i++) busy.add(pos(top, steps.get(i)).asLong());
        }

        @Override
        BlockPos at() {
            return pos(top, steps.get(Math.min(next, steps.size() - 1)));
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            while (next < steps.size()) {
                PitPlan.Step s = steps.get(next++);
                if (!mine.cells.contains(s.x(), s.z()) || !level.hasChunkAt(pos(top, s))) continue;
                if (protectedGround(level, pos(top, s))) continue;
                if (hand.distanceToSqr(pos(top, s).getCenter()) > 4 * 4) {
                    next--;
                    return Stroke.WALK;
                }
                boolean worked = s.ramp() ? ramp(level, s) : dig(level, pos(top, s), hand.getMainHandItem(), hand);
                if (worked) return next < steps.size() ? Stroke.MORE : Stroke.LAST;
            }
            return Stroke.NONE;
        }

        private boolean pickStroke = true;

        @Override boolean wearsTool() { return pickStroke; }

        private boolean dig(ServerLevel level, BlockPos p, ItemStack tool, PathfinderMob hand) {
            if (!diggable(level, p) || harvest != null && !safeFace(level, p)) return false;
            BlockState s = level.getBlockState(p);
            if (s.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(s)) return false;   // "needs a better pick"
            pickStroke = harvest == null || s.requiresCorrectToolForDrops() || !s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL);
            var implement = pickStroke ? tool : ItemStack.EMPTY;
            List<ItemStack> drops = s.getFluidState().isEmpty() ? Block.getDrops(s, level, p, null, hand, implement) : List.of();
            if (!level.removeBlock(p, false)) return false;
            Optional<BlockPos> out = harvest == null ? DistrictStock.outCrate(level, mine) : Optional.empty();
            units++;
            for (ItemStack d : drops) {
                made(d);
                if (harvest == null) DistrictStock.output(level, out, p, d);
                else harvest.collect(level, p, d);
            }
            if (harvest == null) seal(level, p);
            return true;
        }

        /** Water or lava beside a dug cell, and a void or fluid under it, are stopped with cobblestone. */
        private static void seal(ServerLevel level, BlockPos p) {
            for (Direction d : Direction.values()) {
                if (d == Direction.UP) continue;
                BlockPos n = p.relative(d);
                if (!level.hasChunkAt(n) || protectedGround(level, n) || level.getBlockEntity(n) != null) continue;
                BlockState ns = level.getBlockState(n);
                boolean fluid = !level.getFluidState(n).isEmpty() && ns.canBeReplaced();
                boolean voidBelow = d == Direction.DOWN && (ns.isAir() || ns.canBeReplaced());
                if (!fluid && !voidBelow) continue;
                BlockState plug = Blocks.COBBLESTONE.defaultBlockState();
                if (level.isUnobstructed(plug, n, net.minecraft.world.phys.shapes.CollisionContext.empty()))
                    level.setBlockAndUpdate(n, plug);
            }
        }

        private boolean ramp(ServerLevel level, PitPlan.Step s) {
            pickStroke = true;
            BlockPos p = pos(top, s);
            if (!RampsCompat.loaded() || RampsCompat.isRamp(level.getBlockState(p)) || !level.getBlockState(p).isAir()) return false;
            if (stairs == null || s.part() == 0) {
                ItemStack taken = DistrictStock.supplies(level, stores, Hauler.STORES, st -> st.is(ItemTags.STAIRS),
                        s.part() == 0 ? 2 : 1, harvest != null);
                if (taken.isEmpty() || !(taken.getItem() instanceof BlockItem b)) return false;
                stairs = b.getBlock();
            }
            Direction down = switch (s.facing()) {
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
                case NORTH -> Direction.NORTH;
            };
            RampsCompat.lay(level, p, down, s.part(), stairs);
            if (s.part() == 0 && s.layer() % 2 == 0) torch(level, p.relative(down.getCounterClockWise()));
            return true;
        }

        /** A torch from the stores on the ledge outside the ramp's top: the first open spot it can stand, one or two up. */
        private void torch(ServerLevel level, BlockPos outside) {
            BlockState t = Blocks.TORCH.defaultBlockState();
            for (int k = 1; k <= 2; k++) {
                BlockPos at = outside.above(k);
                if (!level.getBlockState(at).isAir() || !t.canSurvive(level, at)) continue;
                if (!DistrictStock.supplies(level, stores, Hauler.STORES, st -> st.is(Items.TORCH), 1, harvest != null).isEmpty()) level.setBlockAndUpdate(at, t);
                return;
            }
        }
    }
}
