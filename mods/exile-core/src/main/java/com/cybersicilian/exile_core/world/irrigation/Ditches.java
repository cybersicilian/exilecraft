package com.cybersicilian.exile_core.world.irrigation;

import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * How a ditch finds its water (#475 step 3). A run is the ditch blocks joined side to side, stepping up or down one
 * block at most, {@link #RUN} blocks at most. Its heads are the water stores standing beside any block of the run: a
 * cistern, dew cairn or well, or any block with a fluid handler (a Create tank or pipe). Ollas and drip lines are
 * not heads; they water their own patch.
 */
public final class Ditches {
    /** The longest run searched, in ditch blocks. */
    static final int RUN = 96;
    /** A ditch waters farmland this far out, as a water block does. */
    static final int REACH = 4;

    private Ditches() {}

    /** Whether a ditch dug at {@code pos} would join a ditch or stand beside a water store. */
    static boolean joins(ServerLevel level, BlockPos pos) {
        for (Direction d : Irrigators.sides()) {
            BlockPos p = pos.relative(d);
            if (ditchAt(level, p) != null || store(level, p, d.getOpposite()) != null) return true;
        }
        return false;
    }

    /** The ditch block at {@code p}, one up or one down (a run steps with the ground), or null. */
    @Nullable
    private static BlockPos ditchAt(ServerLevel level, BlockPos p) {
        for (BlockPos q : new BlockPos[] {p, p.above(), p.below()}) {
            if (level.getBlockState(q).getBlock() instanceof DitchBlock) return q.immutable();
        }
        return null;
    }

    /** The water store at {@code p} as seen from {@code side}, or null: a capture block or a fluid handler, not a waterer. */
    @Nullable
    private static IFluidHandler store(ServerLevel level, BlockPos p, Direction side) {
        var be = level.getBlockEntity(p);
        if (be == null || be instanceof WatererBlockEntity) return null;
        if (be instanceof CaptureBlockEntity capture) return capture.handler();
        return level.getCapability(Capabilities.FluidHandler.BLOCK, p, side);
    }

    private static boolean shut(ServerLevel l, BlockPos at) {
        var gate = at.above();
        var s = l.getBlockState(gate);
        return s.is(net.minecraft.tags.BlockTags.FENCE_GATES)
                && !s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
                && com.cybersicilian.exile_core.skills.FieldMarks.markedAt(l, gate, "sluice");
    }

    public static boolean waterBanks(ServerLevel l, BlockPos at) {
        if (!fed(l, at)) return false;
        moisten(l, at);
        return true;
    }

    /** Both halves must recalculate when a sluice divides or reconnects the run. */
    public static void refreshRun(ServerLevel l, BlockPos at) {
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(at);
        while (!queue.isEmpty() && seen.size() < RUN) {
            var b = queue.removeFirst();
            if (!seen.add(b)) continue;
            l.scheduleTick(b, Irrigators.DITCH.get(), 1);
            for (Direction d : Irrigators.sides()) {
                if (!l.hasChunkAt(b.relative(d))) continue;
                var n = ditchAt(l, b.relative(d));
                if (n != null) queue.add(n);
            }
        }
    }

    /** The stores beside the run that {@code ditch} belongs to. */
    static List<IFluidHandler> heads(ServerLevel level, BlockPos ditch) {
        List<IFluidHandler> heads = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(ditch.immutable());
        seen.add(ditch.immutable());
        while (!open.isEmpty() && seen.size() <= RUN) {
            BlockPos at = open.poll();
            if (shut(level, at)) continue;
            for (Direction d : Irrigators.sides()) {
                BlockPos side = at.relative(d);
                if (!level.hasChunkAt(side)) continue;
                IFluidHandler h = store(level, side, d.getOpposite());
                if (h != null && !heads.contains(h)) heads.add(h);
                BlockPos next = ditchAt(level, side);
                if (next != null && seen.add(next)) open.add(next);
            }
        }
        return heads;
    }

    /** Whether the run holds water: any head has some. */
    static boolean fed(ServerLevel level, BlockPos ditch) {
        for (IFluidHandler h : heads(level, ditch)) {
            if (h.drain(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.SIMULATE).getAmount() > 0) return true;
        }
        return false;
    }

    /** Wets the farmland within {@link #REACH} of a wet ditch, at its level and one below. */
    static void moisten(ServerLevel level, BlockPos ditch) {
        BlockState channel = level.getBlockState(ditch);
        for (BlockPos p : BlockPos.betweenClosed(ditch.offset(-REACH, -1, -REACH), ditch.offset(REACH, 0, REACH))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof FarmBlock && ClayLining.reaches(channel, ditch, p)
                    && s.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE)
                level.setBlock(p, s.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * A stage's draw for the crop on {@code farmland}: taken from the heads of the nearest wet ditch within
     * {@link #REACH}. Returns the mB taken (0 when no ditch waters this farmland).
     */
    public static int draw(ServerLevel level, BlockPos farmland, int mb) {
        if (mb <= 0) return 0;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(farmland.offset(-REACH, 0, -REACH), farmland.offset(REACH, 1, REACH))) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof DitchBlock) || !s.getValue(DitchBlock.WET)
                    || !ClayLining.reaches(s, p, farmland)) continue;
            double d = p.distSqr(farmland);
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        if (best == null) return 0;
        int got = 0;
        for (IFluidHandler h : heads(level, best)) {
            if (got >= mb) break;
            got += h.drain(new FluidStack(Fluids.WATER, mb - got), IFluidHandler.FluidAction.EXECUTE).getAmount();
        }
        if (got < mb) level.scheduleTick(best, level.getBlockState(best).getBlock(), 1);   // ran dry: the ditch shows it
        return got;
    }
}
