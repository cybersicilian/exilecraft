package com.cybersicilian.exile_core.world.gen;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import net.minecraft.world.level.ChunkPos;

/**
 * One level's chunk steps run off the worldgen queue, each holding the chunks it writes (its own chunk and those within
 * its write radius) while it runs, so no two steps that write the same chunk run at once (#1317). A step whose area is
 * taken waits, and later steps that touch its area queue behind it (first come, first served per chunk, so a features
 * step's nine chunks are never starved by single-chunk steps); nothing blocks a worker thread, and a running step never
 * waits on another, so there is no deadlock. The order between steps of different chunks is still vanilla's: a chunk
 * step is only asked for once its dependencies are done.
 */
final class WriteAreas {
    private record Job(ChunkPos pos, int radius, Supplier<CompletableFuture<Object>> work, CompletableFuture<Object> result) {
    }

    private final Executor workers;
    private final LongOpenHashSet held = new LongOpenHashSet();
    private final LinkedList<Job> waiting = new LinkedList<>();

    WriteAreas(Executor workers) {
        this.workers = workers;
    }

    /** Runs {@code work} on the workers once the chunks within {@code radius} of {@code pos} are free. */
    @SuppressWarnings("unchecked")
    <T> CompletableFuture<T> submit(ChunkPos pos, int radius, Supplier<CompletableFuture<T>> work) {
        Job job = new Job(pos, radius, (Supplier<CompletableFuture<Object>>) (Supplier<?>) work, new CompletableFuture<>());
        boolean go;
        synchronized (this) {
            go = !behindWaiting(job) && take(job);
            if (!go) {
                waiting.add(job);
            }
        }
        if (go) {
            start(job);
        }
        return (CompletableFuture<T>) job.result;
    }

    private void start(Job job) {
        CompletableFuture.supplyAsync(job.work, workers)
                .thenCompose(f -> f)
                .whenComplete((value, error) -> {
                    release(job);
                    if (error != null) {
                        job.result.completeExceptionally(error);
                    } else {
                        job.result.complete(value);
                    }
                });
    }

    private void release(Job done) {
        List<Job> ready = new ArrayList<>();
        synchronized (this) {
            mark(done, false);
            LongOpenHashSet queued = new LongOpenHashSet();
            for (Iterator<Job> it = waiting.iterator(); it.hasNext(); ) {
                Job next = it.next();
                if (!touches(next, queued) && take(next)) {
                    it.remove();
                    ready.add(next);
                } else {
                    area(next, queued);
                }
            }
        }
        ready.forEach(this::start);
    }

    /** True when the job touches a waiting job's chunks; under the lock. */
    private boolean behindWaiting(Job job) {
        for (Job w : waiting) {
            if (Math.abs(w.pos.x - job.pos.x) <= w.radius + job.radius
                    && Math.abs(w.pos.z - job.pos.z) <= w.radius + job.radius) {
                return true;
            }
        }
        return false;
    }

    private static boolean touches(Job job, LongOpenHashSet chunks) {
        for (int x = job.pos.x - job.radius; x <= job.pos.x + job.radius; x++) {
            for (int z = job.pos.z - job.radius; z <= job.pos.z + job.radius; z++) {
                if (chunks.contains(ChunkPos.asLong(x, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void area(Job job, LongOpenHashSet into) {
        for (int x = job.pos.x - job.radius; x <= job.pos.x + job.radius; x++) {
            for (int z = job.pos.z - job.radius; z <= job.pos.z + job.radius; z++) {
                into.add(ChunkPos.asLong(x, z));
            }
        }
    }

    /** Takes the job's chunks if none is held; under the lock. */
    private boolean take(Job job) {
        for (int x = job.pos.x - job.radius; x <= job.pos.x + job.radius; x++) {
            for (int z = job.pos.z - job.radius; z <= job.pos.z + job.radius; z++) {
                if (held.contains(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        mark(job, true);
        return true;
    }

    private void mark(Job job, boolean on) {
        for (int x = job.pos.x - job.radius; x <= job.pos.x + job.radius; x++) {
            for (int z = job.pos.z - job.radius; z <= job.pos.z + job.radius; z++) {
                if (on) {
                    held.add(ChunkPos.asLong(x, z));
                } else {
                    held.remove(ChunkPos.asLong(x, z));
                }
            }
        }
    }
}
