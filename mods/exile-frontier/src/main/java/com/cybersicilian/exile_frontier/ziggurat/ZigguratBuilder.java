package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Raises a ziggurat a few layers a tick, bottom up, so it rises out of the sand in about three seconds; and razes a
 * collapsed one top down, so it sinks back into it. Each job holds a chunk ticket over the plinth while it works.
 */
public final class ZigguratBuilder {
    static final TicketType<ChunkPos> TICKET =
            TicketType.create("exile_frontier_ziggurat", Comparator.comparingLong(ChunkPos::toLong));
    /** Cells looked at per tick, across all jobs. */
    static final int BUDGET = 14_000;
    /** Ticks a job waits for its chunks before loading the rest itself. */
    private static final int MAX_WAIT = 200;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<Integer, Job> JOBS = new LinkedHashMap<>();

    private static final class Job {
        final Ziggurat zg;
        final boolean raze;
        int dy;
        int waited;
        /** Ticks the job has been worked, and nanoseconds spent working it (logged when it ends, #1556). */
        int ticks;
        long nanos;
        Map<Long, BlockState> layout;

        Job(Ziggurat zg, boolean raze) {
            this.zg = zg;
            this.raze = raze;
            this.dy = raze ? top() : -Ziggurat.PLINTH_DEPTH;
        }
    }

    private ZigguratBuilder() {
    }

    static int top() {
        return ZigguratPlan.roofY() + Ziggurat.SHRINE_HEIGHT;
    }

    /** Queues a site's raising (no-op while it has a job or is already standing). */
    public static void raise(ServerLevel level, Ziggurat zg) {
        if (zg.built || JOBS.containsKey(zg.id)) {
            return;
        }
        JOBS.put(zg.id, new Job(zg, false));
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(new BlockPos(zg.x, 0, zg.z)), 3, chunk(zg));
    }

    /** Empties every reward chest, rolled or not: nothing is left to find. */
    static void empty(ServerLevel level, Ziggurat zg) {
        for (BlockPos p : zg.chests) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof RandomizableContainer r) {
                r.setLootTable(null);
            }
            if (be instanceof Container c) {
                c.clearContent();
            }
        }
    }

    /** Queues a collapsed ziggurat's razing, replacing any raising in progress. */
    public static void raze(ServerLevel level, Ziggurat zg) {
        Job old = JOBS.get(zg.id);
        if (old != null && old.raze) {
            return;
        }
        empty(level, zg); // the chests go with their contents, never spilled
        if (old == null) {
            level.getChunkSource().addRegionTicket(TICKET, chunk(zg), 3, chunk(zg));
        }
        JOBS.put(zg.id, new Job(zg, true));
    }

    public static boolean busy(Ziggurat zg) {
        return JOBS.containsKey(zg.id);
    }

    private static ChunkPos chunk(Ziggurat zg) {
        return new ChunkPos(new BlockPos(zg.x, 0, zg.z));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        int budget = BUDGET;
        Iterator<Job> it = JOBS.values().iterator();
        while (it.hasNext() && budget > 0) {
            Job job = it.next();
            long start = System.nanoTime();
            int used = step(level, job, budget);
            job.ticks++;
            job.nanos += System.nanoTime() - start;
            if (used < 0) {
                level.getChunkSource().removeRegionTicket(TICKET, chunk(job.zg), 3, chunk(job.zg));
                it.remove();
                finish(level, job);
            } else {
                budget -= used;
            }
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        JOBS.clear(); // unfinished sites are picked up again when a player comes near
        ZigguratMonsters.reset();
    }

    /** Works a job within the budget; the cells used, or -1 when it is done. */
    private static int step(ServerLevel level, Job job, int budget) {
        Ziggurat zg = job.zg;
        if (job.layout == null) {
            if (!job.raze && !loaded(level, zg) && job.waited++ < MAX_WAIT) {
                return 0;
            }
            if (!job.raze && !zg.sited) {
                zg.baseY = baseY(level, zg);
                zg.sited = true;
                ZigguratData.get(level.getServer()).changed();
            }
            job.layout = job.raze ? Map.of() : ZigguratLayout.of(zg.seed);
            level.playSound(null, zg.at(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 4.0F, 0.5F);
        }
        int used = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (used < budget) {
            if (job.raze ? job.dy < -2 : job.dy > top()) {
                return -1;
            }
            int e = ZigguratShell.extent(job.dy);
            for (int dx = -e; dx <= e; dx++) {
                for (int dz = -e; dz <= e; dz++) {
                    p.set(zg.x + dx, zg.baseY + job.dy, zg.z + dz);
                    BlockState want = job.raze ? razed(level.getBlockState(p), job.dy)
                            : build(job.layout, dx, job.dy, dz, level.getBlockState(p));
                    if (want != null && level.getBlockState(p) != want) {
                        level.setBlock(p, want, FLAGS);
                    }
                }
            }
            used += (2 * e + 1) * (2 * e + 1);
            if (job.dy % 12 == 0) {
                level.playSound(null, zg.at(0, Math.max(1, job.dy), 0), SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 6.0F, 0.6F);
            }
            job.dy += job.raze ? -1 : 1;
        }
        return used;
    }

    private static BlockState build(Map<Long, BlockState> layout, int dx, int dy, int dz, BlockState current) {
        BlockState own = layout.get(BlockPos.asLong(dx, dy, dz));
        if (own != null) {
            return own;
        }
        BlockState shell = ZigguratShell.at(dx, dy, dz);
        // Deep in the plinth, natural rock stays; only voids and loose ground are filled.
        if (shell != null && dy < -3 && current.isSolid() && !(current.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)) {
            return null;
        }
        return shell;
    }

    private static BlockState razed(BlockState current, int dy) {
        if (current.isAir()) {
            return null;
        }
        return dy >= 1 ? ZigguratShell.AIR : ZigguratRegistry.SCINTILLANT_SAND.get().defaultBlockState();
    }

    private static void finish(ServerLevel level, Job job) {
        Ziggurat zg = job.zg;
        if (job.raze) {
            zg.razed = true;
        } else {
            zg.built = true;
            level.playSound(null, zg.foot(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 8.0F, 0.7F);
            ExileFrontier.LOG.info("Ziggurat {} raised at {} {} {} in {} ticks ({} waiting for chunks), {} ms of work",
                    zg.id, zg.x, zg.baseY, zg.z, job.ticks, job.waited, job.nanos / 1_000_000);
        }
        ZigguratData.get(level.getServer()).changed();
    }

    private static boolean loaded(ServerLevel level, Ziggurat zg) {
        int h = ZigguratPlan.plinthHalf();
        for (int cx = (zg.x - h) >> 4; cx <= (zg.x + h) >> 4; cx++) {
            for (int cz = (zg.z - h) >> 4; cz <= (zg.z + h) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The plinth top: the footprint's median ground, above the sea and low enough for the shrine to fit. */
    static int baseY(ServerLevel level, Ziggurat zg) {
        int h = ZigguratPlan.outerHalf(1);
        int[] heights = new int[25];
        int i = 0;
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                heights[i++] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, zg.x + a * h / 2, zg.z + b * h / 2);
            }
        }
        Arrays.sort(heights);
        int y = Math.max(heights[12] - 1, level.getSeaLevel() + 1);
        return Math.min(y, level.getMaxBuildHeight() - top() - 2);
    }
}
