package com.cybersicilian.exile_core.skills;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import java.util.BitSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

/** Incremental face-connected volume. Never load or generate chunks on behalf of a survey. */
final class SeamSurvey {
    private static final Map<ServerPlayer,SeamSurvey> ACTIVE = new WeakHashMap<>();
    private static final Direction[] SIDES = Direction.values();
    private final Long2ObjectOpenHashMap<BitSet> visited = new Long2ObjectOpenHashMap<>();
    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    private final ServerLevel level;
    private final BlockPos origin;
    private final Block rock;
    private long count;
    private boolean frontier;

    private SeamSurvey(ServerLevel level, BlockPos origin) {
        this.level = level;
        this.origin = origin.immutable();
        rock = level.getBlockState(origin).getBlock();
        offer(origin);
    }

    static void begin(ServerPlayer p, BlockPos at) {
        var scan = ACTIVE.get(p);
        if (scan != null && scan.origin.equals(at) && scan.level == p.level()) return;
        ACTIVE.put(p,new SeamSurvey(p.serverLevel(),at));
        tick(p);
    }

    private void offer(BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return;
        long key = SectionPos.asLong(pos.getX() >> 4,pos.getY() >> 4,pos.getZ() >> 4);
        var bits = visited.computeIfAbsent(key, ignored -> new BitSet(4096));
        int bit = SectionPos.sectionRelativePos(pos);
        if (bits.get(bit)) return;
        bits.set(bit);
        queue.enqueue(pos.asLong());
    }

    static void tick(ServerPlayer p) {
        if (ACTIVE.isEmpty()) return;
        var scan = ACTIVE.get(p);
        if (scan == null) return;
        if (!p.isAlive() || p.level() != scan.level || !scan.origin.closerToCenterThan(p.position(),16)
                || !ExileSkills.has(p,OddJobsWaveEightPerks.SEAM_READ)) {
            ACTIVE.remove(p);
            return;
        }
        if (scan.advance(1024)) {
            ACTIVE.remove(p);
            PerkAction.tell(p,p,scan.rock.getName().getString()+" × "+scan.count+(scan.frontier ? "+" : ""));
        } else if (p.tickCount % 20 == 0) {
            p.displayClientMessage(scan.rock.getName().copy().append(" × "+scan.count+"…"),true);
        }
    }

    private boolean advance(int budget) {
        var b = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && budget-- > 0) {
            long packed = queue.dequeueLong();
            b.set(packed);
            if (!level.hasChunkAt(b)) {
                frontier = true;
                continue;
            }
            if (!level.getBlockState(b).is(rock)) continue;
            count++;
            for (Direction side : SIDES) offer(b.set(packed).move(side));
        }
        return queue.isEmpty();
    }
}
