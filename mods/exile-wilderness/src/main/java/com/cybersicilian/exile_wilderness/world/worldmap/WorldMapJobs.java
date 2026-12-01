package com.cybersicilian.exile_wilderness.world.worldmap;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The map's worker threads (low priority, daemon) and its one way of working: a grid a row at a time. */
final class WorldMapJobs {
    private WorldMapJobs() {
    }

    static ExecutorService pool(int threads) {
        return Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "Exile-WorldMap");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
    }

    /** Runs row(j) for every j below rows on the pool, saying "{what}: n%" every tenth. */
    static void rows(ExecutorService pool, int rows, IntConsumer row, String what, Consumer<String> progress)
            throws Exception {
        AtomicInteger done = new AtomicInteger();
        int tenth = Math.max(1, rows / 10);
        List<Future<?>> jobs = new ArrayList<>(rows);
        for (int j = 0; j < rows; j++) {
            int r = j;
            jobs.add(pool.submit(() -> {
                row.accept(r);
                int n = done.incrementAndGet();
                if (n % tenth == 0) {
                    progress.accept("World map: " + what + " " + 100 * n / rows + "%");
                }
            }));
        }
        for (Future<?> f : jobs) {
            f.get();
        }
    }
}
